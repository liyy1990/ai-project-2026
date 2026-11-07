package com.finance.core.react.harness;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * ReAct 事件总线 —— 生产底座 Fact Protocol 的事件广播层
 *
 * <p>{@link ReActEngine} 在每个状态节点 emit 的 {@link ReActEvent} 会同时推送给所有订阅者：</p>
 * <ul>
 *   <li>SSE Controller：向前端推送实时执行轨迹</li>
 *   <li>审计日志 Listener：落库 finance_react_audit_log</li>
 *   <li>OTel Bridge：桥接到 OpenTelemetry Collector</li>
 * </ul>
 *
 * <p><b>当前实现</b>：SSE 推送 + 日志兜底；审计落库 / OTel 桥接暂未接入。</p>
 */
@Slf4j
@Component
public class ReActEventBus {

    /** runId → 订阅者列表 */
    private final Map<String, List<Consumer<ReActEvent>>> subscribers = new ConcurrentHashMap<>();
    /** 全局订阅者（所有 run 的事件都收到，用于审计/OTel） */
    private final List<Consumer<ReActEvent>> globalSubscribers = new CopyOnWriteArrayList<>();

    /** 订阅指定 runId 的事件 */
    public void subscribe(String runId, Consumer<ReActEvent> consumer) {
        subscribers.computeIfAbsent(runId, k -> new CopyOnWriteArrayList<>()).add(consumer);
    }

    /** 取消订阅 */
    public void unsubscribe(String runId, Consumer<ReActEvent> consumer) {
        List<Consumer<ReActEvent>> list = subscribers.get(runId);
        if (list != null) list.remove(consumer);
    }

    /** 全局订阅（所有 run 的事件） */
    public void addGlobalSubscriber(Consumer<ReActEvent> consumer) {
        globalSubscribers.add(consumer);
    }

    /** 广播事件（ReActEngine 构造器注入这个方法作为 EventEmitter） */
    public void emit(ReActEvent event) {
        // 兜底日志
        log.debug("[ReActEvent] {} runId={} iter={} state={}",
                event.getType(), event.getTraceId(), event.getIteration(), event.getState());

        // runId 定向推送（SSE 用）
        List<Consumer<ReActEvent>> list = subscribers.get(event.getTraceId());
        if (list != null) {
            for (Consumer<ReActEvent> sub : list) {
                try {
                    sub.accept(event);
                } catch (Exception e) {
                    log.warn("[ReActEventBus] 订阅者执行异常: {}", e.getMessage());
                }
            }
        }
        // 全局订阅（审计落库 / OTel，当前暂无）
        for (Consumer<ReActEvent> sub : globalSubscribers) {
            try {
                sub.accept(event);
            } catch (Exception e) {
                log.warn("[ReActEventBus] 全局订阅者异常: {}", e.getMessage());
            }
        }
    }
}
