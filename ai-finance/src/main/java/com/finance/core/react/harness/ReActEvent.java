package com.finance.core.react.harness;

import lombok.Builder;
import lombok.Data;
import lombok.extern.jackson.Jacksonized;

import java.time.Instant;
import java.util.Map;

/**
 * 事件驱动的 Fact Protocol —— 文章 4.1 节
 *
 * <p>将单次 ReAct 任务拆解为细粒度标准化事件，形成完整事件链路，
 * 让开发与运维人员能够清晰看到每一轮迭代的完整细节。</p>
 *
 * <p><b>当前状态</b>：事件生产（emit）已在 ReActEngine 各状态节点触发，
 * 但事件总线（统一上报、统一存储、统一展示）需依赖外部基础设施，
 * 暂以日志 + 审计表形式兜底，后续接入 OTel / Langfuse。</p>
 */
@Data
@Builder
@Jacksonized
public class ReActEvent {

    /** run.started / think.created / tool.call.created / tool.call.running / tool.call.finished / artifact.created / run.finished */
    private final String type;

    /** 全局唯一 trace_id（同时复用 runId） */
    private final String traceId;

    /** 当前迭代轮次 */
    private final Integer iteration;

    /** 当前状态机状态 */
    private final ReActState state;

    /** 事件负载（不同 type 结构不同） */
    private final Map<String, Object> payload;

    private final Instant timestamp;

    public static ReActEvent of(String type, String traceId, Integer iteration,
                                ReActState state, Map<String, Object> payload) {
        return ReActEvent.builder()
                .type(type)
                .traceId(traceId)
                .iteration(iteration)
                .state(state)
                .payload(payload)
                .timestamp(Instant.now())
                .build();
    }
}
