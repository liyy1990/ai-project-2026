package com.finance.core.react.harness;

import lombok.extern.slf4j.Slf4j;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * 多层级硬性熔断与终止机制 —— 文章 2.2 节
 *
 * <p>LLM 本身不具备自我终止能力，必须通过工程层强制约束。</p>
 * <ul>
 *   <li>最大迭代次数熔断（Max Iterations）—— 常规业务配置 8~15 轮，触顶强制 ERROR</li>
 *   <li>全局超时熔断 —— 防止单任务长期占用线程</li>
 *   <li>无效循环识别熔断（生产级高阶优化）—— 检测连续多轮工具调用参数/返回/推理是否高度重复</li>
 * </ul>
 */
@Slf4j
public class CircuitBreaker {

    private final int maxIterations;
    private final Duration globalTimeout;
    /** 无效循环识别：连续多少轮重复算一次空转 */
    private final int stuckThreshold;

    private final Instant startTime;
    private int iteration = 0;
    /** 历史工具调用签名（用于无效循环检测） */
    private final Deque<String> recentSignatures = new ArrayDeque<>();
    /** 连续空转计数 */
    private int stuckCount = 0;

    public CircuitBreaker(int maxIterations, Duration globalTimeout, int stuckThreshold) {
        this.maxIterations = maxIterations;
        this.globalTimeout = globalTimeout;
        this.stuckThreshold = stuckThreshold;
        this.startTime = Instant.now();
    }

    /** 检查 + 自增迭代轮次 */
    public void tick() {
        iteration++;
        if (iteration > maxIterations) {
            throw new MaxTurnsExceededException(
                    String.format("超出最大迭代次数 %d 轮，强制终止", maxIterations));
        }
        if (Duration.between(startTime, Instant.now()).compareTo(globalTimeout) > 0) {
            throw new TaskTimeoutException(
                    String.format("全局超时 %s，强制终止", globalTimeout));
        }
    }

    /**
     * 无效循环检测：若新签名与最近 N 个相同，则 stuckCount++；否则清零
     *
     * @param toolSignature 形如 "toolName(param1=xxx,param2=yyy)" 的指纹
     */
    public void checkStuck(String toolSignature) {
        String last = recentSignatures.peekLast();
        if (last != null && last.equals(toolSignature)) {
            stuckCount++;
            if (stuckCount >= stuckThreshold) {
                throw new StuckLoopException(String.format(
                        "检测到连续 %d 轮相同工具调用，判定为无效循环，主动终止。"
                                + "最近签名: %s", stuckCount, toolSignature));
            }
        } else {
            stuckCount = 0;
        }
        recentSignatures.addLast(toolSignature);
        if (recentSignatures.size() > stuckThreshold * 2) {
            recentSignatures.pollFirst();
        }
    }

    public int getIteration() { return iteration; }

    /** 异常类型 —— 文章 2.2 节三种熔断 */
    public static class MaxTurnsExceededException extends RuntimeException {
        public MaxTurnsExceededException(String msg) { super(msg); }
    }
    public static class TaskTimeoutException extends RuntimeException {
        public TaskTimeoutException(String msg) { super(msg); }
    }
    public static class StuckLoopException extends RuntimeException {
        public StuckLoopException(String msg) { super(msg); }
    }
}
