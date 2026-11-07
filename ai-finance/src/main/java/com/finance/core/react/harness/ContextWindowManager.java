package com.finance.core.react.harness;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;

import java.util.ArrayList;
import java.util.List;

/**
 * 精细化上下文窗口治理 —— 文章 2.1 节
 *
 * <p>ReAct 是多轮累积式推理，若不加治理会导致 Token 无限膨胀、成本失控、任务卡死。</p>
 * <p>生产环境标准方案：<b>滑动窗口 + 智能摘要双策略</b>：</p>
 * <ol>
 *   <li>滑动窗口：保留最近 N 轮完整交互细节，保证近期推理链路完整</li>
 *   <li>智能自动摘要：对超窗的历史对话与推理记录进行批量压缩，提炼核心结论、关键参数、决策依据</li>
 * </ol>
 *
 * <p><b>当前实现</b>：滑动窗口已做；智能摘要调用 LLM 压缩（摘要模型可独立于主模型）。</p>
 */
@Slf4j
public class ContextWindowManager {

    /** 保留最近多少轮完整 Thought/Action/Observation */
    private final int keepRecentRounds;
    /** 触发摘要的历史轮次阈值 */
    private final int summarizeAfterRounds;
    /** 独立摘要模型（可为 null，为 null 时复用主 chatModel） */
    private final DashScopeChatModel summarizeModel;

    private String rollingSummary = "";

    public ContextWindowManager(int keepRecentRounds, int summarizeAfterRounds,
                                DashScopeChatModel summarizeModel) {
        this.keepRecentRounds = keepRecentRounds;
        this.summarizeAfterRounds = summarizeAfterRounds;
        this.summarizeModel = summarizeModel;
    }

    /**
     * 将完整历史消息列表精简为「滑动窗口 + 滚动摘要」
     *
     * @param allMessages 完整历史（system + user + assistant + tool 等）
     * @return 精简后的可直接喂给 LLM 的消息列表
     */
    public List<Message> apply(List<Message> allMessages) {
        // 1. 拆分：system 保留，user+assistant+tool 是对话历史
        List<Message> system = new ArrayList<>();
        List<Message> history = new ArrayList<>();
        for (Message m : allMessages) {
            if (m instanceof SystemMessage) system.add(m);
            else history.add(m);
        }

        // 2. 轮次检查（粗略按 user message 数算轮次）
        long userCount = history.stream().filter(m -> m instanceof UserMessage).count();
        if (userCount > summarizeAfterRounds) {
            log.info("[ContextWindow] 历史轮次 {} 超过阈值 {}，触发智能摘要", userCount, summarizeAfterRounds);
            triggerSummary(history);
        }

        // 3. 滑动窗口：只保留最近 keepRecentRounds 轮的完整细节
        List<Message> slim = new ArrayList<>();
        slim.addAll(system);
        if (!rollingSummary.isBlank()) {
            slim.add(new SystemMessage(
                    "【历史对话摘要（由系统自动压缩生成，供参考）】\n" + rollingSummary));
        }
        // 从后往前数 keepRecentRounds 轮，把这些完整保留
        int rounds = 0;
        for (int i = history.size() - 1; i >= 0; i--) {
            Message m = history.get(i);
            slim.add(0, m);
            if (m instanceof UserMessage) rounds++;
            if (rounds >= keepRecentRounds) break;
        }

        log.debug("[ContextWindow] 精简前 {} 条 → 精简后 {} 条，摘要长度 {}",
                allMessages.size(), slim.size(), rollingSummary.length());
        return slim;
    }

    /** 触发智能摘要：把较早的历史喂给 LLM 压缩 */
    private void triggerSummary(List<Message> history) {
        try {
            DashScopeChatModel model = summarizeModel;
            if (model == null) return; // 无模型则跳过摘要（避免阻塞）

            // 取较早的一半做摘要
            int mid = history.size() / 2;
            List<Message> oldPart = history.subList(0, mid);
            List<Message> promptList = new ArrayList<>();
            promptList.add(new SystemMessage(
                    "你是一位 AI 对话历史压缩助手。请将以下 ReAct 智能体的 Thought/Action/Observation 历史"
                            + "压缩为一段高密摘要，保留：关键决策依据、重要工具调用参数与结果、核心结论。"
                            + "不要编造内容。输出不超过 300 字。"));
            promptList.addAll(oldPart);

            ChatResponse resp = model.call(new Prompt(promptList));
            String newChunk = resp.getResult().getOutput().getText() == null
                    ? "" : resp.getResult().getOutput().getText();
            rollingSummary = (rollingSummary.isBlank() ? "" : rollingSummary + "\n---\n") + newChunk;
            log.info("[ContextWindow] 智能摘要完成，当前摘要总长度={}", rollingSummary.length());
        } catch (Exception e) {
            log.warn("[ContextWindow] 智能摘要失败，本轮跳过: {}", e.getMessage());
        }
    }
}
