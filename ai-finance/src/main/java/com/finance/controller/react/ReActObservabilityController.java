package com.finance.controller.react;

import com.finance.core.react.harness.ReActCheckpointService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * ReAct 可观测 / 审计 / Checkpoint 查询 Controller
 *
 * <p>前端"金融模块"下的三个二级菜单对应当前接口：</p>
 * <ul>
 *   <li>运行面板 → ReActRuntimeController</li>
 *   <li>可观测 / 工具审计 / 断点续跑 → 当前 Controller</li>
 * </ul>
 *
 * <p><b>当前实现</b>：接口骨架已出，但审计落库、OTel 桥接、Checkpoint 真实列表需后续完善。
 * 详见项目待办清单 docs/react-harness-todo.md。</p>
 */
@Slf4j
@RestController
@RequestMapping("/finance/v1/react")
@Tag(name = "ReActObservabilityController", description = "ReAct 工具审计 / Checkpoint / 可观测查询")
public class ReActObservabilityController {

    private final ReActCheckpointService checkpointService;

    public ReActObservabilityController(ReActCheckpointService checkpointService) {
        this.checkpointService = checkpointService;
    }

    @Operation(summary = "Checkpoint 列表查询（断点续跑）")
    @GetMapping("/checkpoints/{runId}")
    public List<Map<String, Object>> listCheckpoints(@PathVariable String runId) {
        // TODO ReActCheckpointService 降级模式暂未启用真实快照，后续升级 Graph 版本后恢复
        // 当前返回占位，避免空接口
        return List.of(Map.of(
                "runId", runId,
                "status", "degraded",
                "note", "Checkpoint 未启用；待 ReActCheckpointService 恢复 BaseCheckpointSaver 真实调用"
        ));
    }

    @Operation(summary = "工具审计日志查询（待接入审计表）")
    @GetMapping("/audit/logs")
    public Map<String, Object> listAuditLogs(
            @RequestParam(value = "toolName", required = false) String toolName,
            @RequestParam(value = "runId", required = false) String runId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "20") int size) {
        // TODO 接入 finance_react_audit_log 表，SQL 在 mapper.xml 里
        // 依赖 ReActEngine 的 EventEmitter（ReActEventBus.globalSubscribers）同步落库
        return Map.of(
                "status", "pending",
                "message", "审计表尚未建立；需 ReActEventBus 新增全局订阅者落库后本接口生效",
                "params", Map.of("toolName", toolName, "runId", runId, "page", page, "size", size)
        );
    }

    @Operation(summary = "ReAct 指标汇总（Token / 迭代 / 工具耗时）")
    @GetMapping("/observability/metrics")
    public Map<String, Object> metrics() {
        // TODO 接入 OpenTelemetry / Langfuse / Prometheus 数据源
        // 当前先返回静态占位
        return Map.of(
                "status", "placeholder",
                "note", "OTel 接入待办（文章 4.3 节）；当前指标来自 TokenUsageAspect + Langfuse 部分覆盖",
                "suggestedMetrics", List.of(
                        "LLM 推理耗时 p50/p90/p95",
                        "Token 消耗（prompt/completion/total/cost）",
                        "工具执行延迟分布",
                        "熔断触发次数（MaxTurns/Timeout/StuckLoop）",
                        "HITL 申请/通过/拒绝比率",
                        "任务成功率 / 迭代轮次分布"
                )
        );
    }
}
