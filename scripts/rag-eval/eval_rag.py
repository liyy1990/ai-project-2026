#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
RAG 问答评测脚本（标准库实现，无第三方依赖）

用法：
  python3 eval_rag.py --base http://8.152.218.43 --limit 250 --workers 3 --tag base250

输出（脚本同目录）：
  results_<tag>.jsonl   逐题结果
  metrics_<tag>.json    汇总指标
  report_<tag>.md       Markdown 报告
"""

import argparse
import json
import os
import re
import statistics
import time
import urllib.parse
import urllib.request
from concurrent.futures import ThreadPoolExecutor

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
EVAL_FILE = os.path.join(ROOT, "docs", "评测集250条.jsonl")
if not os.path.exists(EVAL_FILE):
    EVAL_FILE = os.path.join(ROOT, "docs", "评测集.jsonl")

SOURCES = {
    "金融合规": "01-金融合规指引.md",
    "仓储操作": "02-仓储操作手册.md",
    "美团客服": "03-美团客服规则.md",
    "AI技术": "04-AI技术RAG架构.md",
    "Java技术": "05-Java技术高并发.md",
}

# 严格拒答标记：只认明确的“无答案”表达，避免把正常的“不包含/无法确定”判成拒答
REFUSAL_MARKERS = [
    "知识库中没有相关信息",
    "知识库中没有关于",
    "知识库中未收录",
    "知识库未覆盖",
    "知识库中没有找到",
    "没有找到相关信息",
    "未检索到相关",
    "无法回答该问题",
]

ANSWERABLE = {"single_hop", "multi_hop"}


def http_post(base, path, data, token=None, timeout=180):
    body = urllib.parse.urlencode(data).encode()
    req = urllib.request.Request(base + path, data=body)
    if token:
        req.add_header("Authorization", "Bearer " + token)
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.read().decode("utf-8", "ignore")


def login(base, user="admin", password="ai1234"):
    raw = http_post(base, "/api/v1/user/login", {"userName": user, "password": password})
    return json.loads(raw)["data"]["token"]


def ask(base, token, question, topic, source):
    start = time.time()
    try:
        text = http_post(base, "/api/v1/aiRag/ragSession",
                         {"message": question, "topic": topic, "sources": source}, token)
        return text, int((time.time() - start) * 1000), None
    except Exception as e:  # noqa: BLE001
        return "", int((time.time() - start) * 1000), str(e)[:200]


def numbers(text):
    return set(re.findall(r"\d+(?:\.\d+)?", text or ""))


def trigrams(text):
    t = re.sub(r"[\s，。；：、（）()【】“”\"'`*#|>]", "", text or "")
    return {t[i:i + 3] for i in range(max(0, len(t) - 2))}


def trigram_recall(answer, truth):
    g = trigrams(truth)
    if not g:
        return 0.0
    return len(g & trigrams(answer)) / len(g)


def is_refusal(answer):
    # 拒答 = 答案很短且开头就是固定拒答语；长答案里引用原文“知识库中未收录”不算拒答
    text = (answer or "").strip()
    return len(text) < 220 and any(m in text[:160] for m in REFUSAL_MARKERS)


def score(item, answer):
    truth = item.get("ground_truth", "")
    qtype = item.get("metadata", {}).get("type", "single_hop")
    gt_nums = numbers(truth)
    num_recall = (len(gt_nums & numbers(answer)) / len(gt_nums)) if gt_nums else 1.0
    gram = trigram_recall(answer, truth)
    refused = is_refusal(answer)
    scene = item["metadata"]["scene"]
    cited = "引用了文档" in (answer or "")
    cited_right = SOURCES[scene] in (answer or "")

    if qtype == "unanswerable":
        passed = refused
        reason = "无答案题已拒答" if refused else "无答案题未拒答"
    else:
        quality = 0.6 * num_recall + 0.4 * min(gram / 0.5, 1.0)
        passed = (not refused) and quality >= 0.6
        if refused:
            reason = "可回答题被误拒答"
        elif quality < 0.6:
            reason = "答案覆盖不足(quality=%.2f)" % quality
        else:
            reason = "通过"
    return {
        "type": qtype, "scene": scene, "num_recall": round(num_recall, 3),
        "trigram": round(gram, 3), "refused": refused, "cited": cited,
        "cited_right": cited_right, "pass": passed, "reason": reason,
    }


def pct(values, p):
    if not values:
        return 0
    v = sorted(values)
    k = (len(v) - 1) * p / 100.0
    lo, hi = int(k), min(int(k) + 1, len(v) - 1)
    return int(v[lo] + (v[hi] - v[lo]) * (k - lo))


def build_report(tag, rows):
    ok = [r for r in rows if r["error"] is None]
    n = len(rows)
    lat = [r["latency_ms"] for r in ok]
    answerable = [r for r in ok if r["score"]["type"] in ANSWERABLE]
    unanswerable = [r for r in ok if r["score"]["type"] == "unanswerable"]

    def rate(items, key):
        return round(100.0 * sum(1 for x in items if x["score"][key]) / len(items), 2) if items else 0

    metrics = {
        "tag": tag, "total": n, "success": len(ok),
        "success_rate": round(100.0 * len(ok) / n, 2),
        "pass_rate": rate(ok, "pass"),
        "num_recall_avg": round(statistics.mean([r["score"]["num_recall"] for r in ok]), 3) if ok else 0,
        "trigram_avg": round(statistics.mean([r["score"]["trigram"] for r in ok]), 3) if ok else 0,
        "citation_rate": rate(ok, "cited"),
        "citation_correct_rate": rate(ok, "cited_right"),
        "false_refusal_rate": round(100.0 * sum(1 for r in answerable if r["score"]["refused"]) / len(answerable), 2)
        if answerable else 0,
        "unanswerable_refusal_rate": rate(unanswerable, "refused"),
        "latency_avg_ms": int(statistics.mean(lat)) if lat else 0,
        "latency_p50_ms": pct(lat, 50), "latency_p95_ms": pct(lat, 95),
        "latency_p99_ms": pct(lat, 99), "latency_max_ms": max(lat) if lat else 0,
        "by_type": {}, "by_scene": {},
    }
    for key, bucket in (("type", "by_type"), ("scene", "by_scene")):
        groups = {}
        for r in ok:
            groups.setdefault(r["score"][key], []).append(r)
        for name, items in sorted(groups.items()):
            metrics[bucket][name] = {
                "count": len(items), "pass_rate": rate(items, "pass"),
                "num_recall": round(statistics.mean([x["score"]["num_recall"] for x in items]), 3),
            }

    with open(os.path.join(os.path.dirname(__file__), "metrics_%s.json" % tag), "w") as f:
        json.dump(metrics, f, ensure_ascii=False, indent=2)

    lines = [
        "# RAG 问答评测报告（%s）" % tag, "",
        "| 指标 | 值 |", "| --- | --- |",
        "| 题目数 / 成功数 | %d / %d |" % (n, len(ok)),
        "| 成功率 | %.2f%% |" % metrics["success_rate"],
        "| 综合通过率 | %.2f%% |" % metrics["pass_rate"],
        "| 数字召回均值 | %.3f |" % metrics["num_recall_avg"],
        "| 3-gram 召回均值 | %.3f |" % metrics["trigram_avg"],
        "| 引用标注率 | %.2f%% |" % metrics["citation_rate"],
        "| 引用正确率 | %.2f%% |" % metrics["citation_correct_rate"],
        "| 可回答题误拒答率 | %.2f%% |" % metrics["false_refusal_rate"],
        "| 无答案题拒答率 | %.2f%% |" % metrics["unanswerable_refusal_rate"],
        "| 平均 / P50 / P95 / P99 / 最大 (ms) | %d / %d / %d / %d / %d |" % (
            metrics["latency_avg_ms"], metrics["latency_p50_ms"], metrics["latency_p95_ms"],
            metrics["latency_p99_ms"], metrics["latency_max_ms"]),
        "", "## 分题型", "", "| 题型 | 数量 | 通过率 | 数字召回 |", "| --- | --- | --- | --- |",
    ]
    for k, v in metrics["by_type"].items():
        lines.append("| %s | %d | %.2f%% | %.3f |" % (k, v["count"], v["pass_rate"], v["num_recall"]))
    lines += ["", "## 分场景", "", "| 场景 | 数量 | 通过率 | 数字召回 |", "| --- | --- | --- | --- |"]
    for k, v in metrics["by_scene"].items():
        lines.append("| %s | %d | %.2f%% | %.3f |" % (k, v["count"], v["pass_rate"], v["num_recall"]))
    fails = [r for r in ok if not r["score"]["pass"]]
    lines += ["", "## 未通过样本（%d 条）" % len(fails), ""]
    for r in fails[:40]:
        lines.append("- [%s/%s] %s → %s：%s" % (
            r["score"]["scene"], r["score"]["type"], r["question"],
            r["score"]["reason"], (r["answer"] or "")[:80].replace("\n", " ")))
    with open(os.path.join(os.path.dirname(__file__), "report_%s.md" % tag), "w") as f:
        f.write("\n".join(lines))
    return metrics


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--base", default="http://8.152.218.43")
    ap.add_argument("--limit", type=int, default=0)
    ap.add_argument("--workers", type=int, default=3)
    ap.add_argument("--tag", default="base250")
    args = ap.parse_args()

    items = [json.loads(l) for l in open(EVAL_FILE, encoding="utf-8") if l.strip()]
    if args.limit:
        items = items[:args.limit]
    tag = args.tag
    token = login(args.base)
    print("登录成功，题目数：%d，并发：%d，目标：%s" % (len(items), args.workers, args.base))

    out_path = os.path.join(os.path.dirname(__file__), "results_%s.jsonl" % tag)
    out = open(out_path, "w", encoding="utf-8")
    topics = []

    def run(idx_item):
        idx, item = idx_item
        scene = item["metadata"]["scene"]
        topic = "ev_%s_%03d" % (tag, idx)
        topics.append(topic)
        answer, latency, err = ask(args.base, token, item["question"], topic, SOURCES[scene])
        row = {"idx": idx, "question": item["question"], "scene": scene,
               "type": item["metadata"]["type"], "answer": answer,
               "latency_ms": latency, "error": err or ("EMPTY" if not answer.strip() else None)}
        if row["error"]:
            row["score"] = {"type": row["type"], "scene": scene, "num_recall": 0, "trigram": 0,
                            "refused": False, "cited": False, "cited_right": False,
                            "pass": False, "reason": "调用失败:" + row["error"]}
        else:
            row["score"] = score(item, answer)
        return row

    rows = []
    start = time.time()
    try:
        with ThreadPoolExecutor(max_workers=args.workers) as pool:
            for i, row in enumerate(pool.map(run, list(enumerate(items))), 1):
                rows.append(row)
                out.write(json.dumps(row, ensure_ascii=False) + "\n")
                out.flush()
                if i % 25 == 0:
                    print("进度 %d/%d，耗时 %.0fs" % (i, len(items), time.time() - start), flush=True)
    finally:
        out.close()
        for t in topics:
            try:
                http_post(args.base, "/api/v1/aiRag/delRagTopic", {"topic": t}, token, timeout=20)
            except Exception:  # noqa: BLE001
                pass

    metrics = build_report(tag, rows)
    print(json.dumps({k: metrics[k] for k in (
        "success_rate", "pass_rate", "num_recall_avg", "trigram_avg",
        "false_refusal_rate", "latency_avg_ms", "latency_p95_ms", "latency_p99_ms")}, ensure_ascii=False))


if __name__ == "__main__":
    main()
