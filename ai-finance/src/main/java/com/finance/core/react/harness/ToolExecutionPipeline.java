package com.finance.core.react.harness;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.ToolCallback;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * 工具执行管道 —— 文章 3.1/3.3/3.4 节
 *
 * <p>生产环境必须将所有工具调用封装为标准化、可治理、可拦截的执行管道：</p>
 * <ul>
 *   <li>前置安全校验（权限 / 频次限流 / 参数合法性）—— 3.1 节</li>
 *   <li>高风险操作 HITL 拦截 —— 3.2 节（见 {@link HitlApprovalInterceptor}）</li>
 *   <li>超时控制 + 异步非阻塞执行 —— 3.3 节</li>
 *   <li>输出智能截断 + 全量审计 —— 3.4 节</li>
 * </ul>
 *
 * <p><b>当前实现</b>：参数校验 + 超时控制 + 输出截断 + 审计（HITL 另由 HitlApprovalInterceptor 协作）。
 * 频次限流采用简单的内存滑动窗口（单机够用，分布式需引入 Redis）。</p>
 */
@Slf4j
public class ToolExecutionPipeline {

    /** 工具名 → 允许参数 key 白名单（防 LLM 注入非法参数） */
    private final Map<String, Set<String>> toolParamWhitelist;
    /** 工具名 → 独立超时 */
    private final Map<String, Duration> toolTimeouts;
    /** 高频工具 QPS 限流（内存滑动窗口，分布式需换 Redis） */
    private final Map<String, RateLimiter> rateLimiters;
    /** 输出截断上限（字符数） */
    private final int outputTruncateChars;
    private final ObjectMapper mapper = new ObjectMapper();

    public ToolExecutionPipeline(Map<String, Set<String>> toolParamWhitelist,
                                  Map<String, Duration> toolTimeouts,
                                  Map<String, Integer> toolQpsLimit,
                                  int outputTruncateChars) {
        this.toolParamWhitelist = toolParamWhitelist;
        this.toolTimeouts = toolTimeouts;
        this.rateLimiters = toolQpsLimit == null ? Map.of()
                : toolQpsLimit.entrySet().stream().collect(
                java.util.stream.Collectors.toMap(
                        Map.Entry::getKey, e -> new RateLimiter(e.getValue())));
        this.outputTruncateChars = outputTruncateChars;
    }

    /**
     * 执行工具：完整管道（改用 Spring AI 标准 ToolCallback.call(String) 接口）
     */
    public ToolResult execute(String toolName, ToolCallback cb,
                              Map<String, Object> args,
                              AuditSink auditSink) {
        // 3.1c 参数合法性校验（白名单过滤）
        validateParams(toolName, args);
        // 3.1b 频次限流
        acquirePermit(toolName);

        Duration timeout = toolTimeouts.getOrDefault(toolName, Duration.ofSeconds(10));
        long start = System.currentTimeMillis();
        try {
            // 把 args Map 用 Jackson 转成真正的 JSON 字符串（ToolCallback.call 期望 JSON）
            String jsonArgs = mapper.writeValueAsString(args == null ? Map.of() : args);

            // 3.3 超时控制（同步包一层 CompletableFuture）
            String rawResult = CompletableFuture.supplyAsync(() -> {
                try {
                    return cb.call(jsonArgs);
                } catch (Exception ex) {
                    throw new RuntimeException(ex);
                }
            }).get(timeout.toMillis(), TimeUnit.MILLISECONDS);

            String resultStr = rawResult == null ? "" : rawResult;
            // 3.4 输出智能截断
            String truncated = truncate(resultStr, toolName);
            long costMs = System.currentTimeMillis() - start;
            log.info("[ToolPipeline] {} 执行成功 cost={}ms len={}", toolName, costMs, truncated.length());
            auditSink.audit(toolName, args, truncated, costMs, true, null);
            return ToolResult.ok(truncated, costMs);
        } catch (Exception e) {
            long costMs = System.currentTimeMillis() - start;
            String errMsg = e.getCause() != null ? e.getCause().getMessage() : e.getMessage();
            log.warn("[ToolPipeline] {} 执行失败 cost={}ms err={}", toolName, costMs, errMsg);
            // 文章 2.3 节：工具异常结构化回传 LLM 自主纠错
            auditSink.audit(toolName, args, errMsg, costMs, false, errMsg);
            return ToolResult.error(errMsg, costMs);
        }
    }

    private void validateParams(String toolName, Map<String, Object> args) {
        Set<String> whitelist = toolParamWhitelist.get(toolName);
        if (whitelist != null) {
            for (String key : args.keySet()) {
                if (!whitelist.contains(key)) {
                    throw new IllegalArgumentException(
                            String.format("工具 %s 收到非法参数: %s（允许: %s）", toolName, key, whitelist));
                }
            }
        }
    }

    private void acquirePermit(String toolName) {
        RateLimiter lim = rateLimiters.get(toolName);
        if (lim != null && !lim.tryAcquire()) {
            throw new IllegalStateException("工具 " + toolName + " 触发频次限流，请稍后重试");
        }
    }

    private String truncate(String raw, String toolName) {
        if (raw == null) return "";
        if (raw.length() <= outputTruncateChars) return raw;
        log.info("[ToolPipeline] {} 输出截断: {} → {}", toolName, raw.length(), outputTruncateChars);
        return raw.substring(0, outputTruncateChars)
                + "\n...[输出已截断，原始长度=" + raw.length() + "，请换更精确的查询参数]";
    }

    /** 审计回调（由 ReActEngine 注入，避免循环依赖） */
    public interface AuditSink {
        void audit(String toolName, Map<String, Object> args, String result,
                   long costMs, boolean success, String errorMsg);
    }

    @lombok.Data
    @lombok.AllArgsConstructor(staticName = "ok")
    @lombok.NoArgsConstructor
    public static class ToolResult {
        private String result;
        private long costMs;
        private boolean success;
        private String error;

        public static ToolResult ok(String result, long costMs) {
            ToolResult r = new ToolResult();
            r.result = result;
            r.costMs = costMs;
            r.success = true;
            return r;
        }
        public static ToolResult error(String error, long costMs) {
            ToolResult r = new ToolResult();
            r.error = error;
            r.costMs = costMs;
            r.success = false;
            return r;
        }
    }

    /** 简易 QPS 限流（单机内存滑窗，分布式需换 Redis） */
    private static class RateLimiter {
        private final int maxQps;
        private final java.util.Deque<Long> window = new java.util.ArrayDeque<>();

        RateLimiter(int maxQps) { this.maxQps = maxQps; }

        synchronized boolean tryAcquire() {
            long now = System.currentTimeMillis();
            while (!window.isEmpty() && now - window.peekFirst() > 1000) {
                window.pollFirst();
            }
            if (window.size() >= maxQps) return false;
            window.addLast(now);
            return true;
        }
    }
}
