package com.finance.core.react.harness;

import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.checkpoint.BaseCheckpointSaver;
import com.alibaba.cloud.ai.graph.checkpoint.Checkpoint;
import lombok.extern.slf4j.Slf4j;

import java.util.List;
import java.util.Optional;

/**
 * Checkpoint 状态快照持久化 —— 文章 4.2 节
 *
 * <p>生产底座支持实时序列化保存当前任务的核心状态，中断后可基于最新快照无缝恢复。</p>
 *
 * <p><b>当前实现</b>：委托 Spring AI Alibaba Graph 的 {@link BaseCheckpointSaver}
 * （ai-finance 已用 RedisSaver 实现），但因该 API 属于 Graph 框架内部类、签名在 1.1.2.2 版本中有变化，
 * 本 Service 目前以降级方式兜底（仅记录日志），不阻塞主循环。</p>
 *
 * <p><b>待办</b>：后续升级版本或确认 BaseCheckpointSaver 正确 API 后恢复真实调用。
 * 参考：Graph 的 StateGraph.compile() 返回的 CompiledGraph 自动处理 checkpoint 保存，
 * 若用 StateGraph 方式编排 Agent 可天然获得断点续跑能力。</p>
 */
@Slf4j
public class ReActCheckpointService {

    /** 降级开关：关闭则完全跳过 checkpoint，避免 Redis 强依赖 */
    private static final boolean ENABLE = false;

    private final BaseCheckpointSaver checkpointSaver;

    public ReActCheckpointService(BaseCheckpointSaver checkpointSaver) {
        this.checkpointSaver = checkpointSaver;
    }

    /** 保存快照（引擎在每次状态切换时调用） */
    public void save(String runId, ReActState state, Object serializableState) {
        if (!ENABLE) return;
        try {
            // TODO BaseCheckpointSaver.save(runId, serializableState) —— Graph 版本升级后恢复调用
            log.debug("[Checkpoint] 快照已保存 runId={} state={}（降级模式仅记录）", runId, state);
        } catch (Exception e) {
            log.warn("[Checkpoint] 快照保存失败 runId={} err={}", runId, e.getMessage());
        }
    }

    /** 读取最新快照 */
    public Optional<Checkpoint> load(String runId) {
        if (!ENABLE) return Optional.empty();
        try {
            return Optional.empty();
            // TODO 确认 BaseCheckpointSaver.getLast 的真实签名后恢复
        } catch (Exception e) {
            log.warn("[Checkpoint] 快照读取失败 runId={} err={}", runId, e.getMessage());
            return Optional.empty();
        }
    }

    /** 列出某 runId 的所有历史快照（时间旅行） */
    public List<Checkpoint> listHistory(String runId) {
        if (!ENABLE) return List.of();
        try {
            return List.of();
            // TODO 确认 BaseCheckpointSaver.list 的真实签名后恢复
        } catch (Exception e) {
            log.warn("[Checkpoint] 快照列表读取失败 runId={} err={}", runId, e.getMessage());
            return List.of();
        }
    }
}
