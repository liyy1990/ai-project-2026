package com.finance.controller.react;

import com.finance.core.react.harness.ReActEngine;
import com.finance.core.react.harness.ReActEvent;
import com.finance.core.react.harness.ReActEventBus;
import com.finance.core.react.harness.ReActState;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * ReAct 运行面板 Controller —— 文章四章 Harness 运行底座
 *
 * <p>提供 SSE 启动 / HITL 审批恢复 / 状态查询 等接口，
 * 前端"金融模块 → 运行面板"页面对应本 Controller。</p>
 */
@Slf4j
@RestController
@RequestMapping("/finance/v1/react")
@Tag(name = "ReActRuntimeController", description = "生产级 ReAct 运行底座 - 启动/恢复/SSE")
public class ReActRuntimeController {

    /** 小贷智能审批 Agent 业务指令 */
    private static final String LOAN_APPROVAL_SYSTEM_PROMPT = """
            你是小贷行业智能审批 Agent。请严格按以下多步决策流程执行：

            【Step 1 · 基础核验】
              调用 CreditReportTool 查询借款人征信报告（信用分、逾期、负债）
                → 参数：idCard（身份证号）, name（姓名）
              调用 AntiFraudScoreTool 查询反欺诈评分
                → 参数：name（姓名）, idCard（身份证号）, mobile（手机号）
              调用 BusinessInfoTool 查询企业主体信息（若为对公申请）
                → 参数：licenseNo（营业执照号）

            【Step 2 · 风控规则校验】
              调用 RiskRuleValidateTool 校验是否命中风控黑名单 / 超限额度 / 禁入行业
                → 参数：amount（申请金额）, termMonths（期限月数）

            【Step 3 · 综合审批决策】
              把前两步的结果综合成 compositeScore（0-100）和 fraudScore（0-99），
              调用 LoanApprovalDecisionTool 生成最终审批决策（额度/利率/结论）。
                → 参数：amount（申请金额）, termMonths（期限月数）, applicantType（个人/企业）
              若工具返回 needHitl=true，则暂停等待人工审批。

            【Step 4 · 输出审批结果】
              审批结论 + 风险提示 + HITL 状态，返回结构化 JSON。

            重要：
            - 调用工具时，args 中的参数名必须与上方列出的完全一致（camelCase），
              不要使用 snake_case（如 id_number / phone_number 都是错误的）。
            - 不要跳过任何步骤。如果某步数据缺失，先调用工具补齐再继续。
            """;


    private final ReActEngine reactEngine;
    private final ReActEventBus eventBus;
    private final ExecutorService sseExecutor = Executors.newCachedThreadPool();

    public ReActRuntimeController(ReActEngine reactEngine, ReActEventBus eventBus) {
        this.reactEngine = reactEngine;
        this.eventBus = eventBus;
    }

    /**
     * SSE 启动小贷智能审批任务
     *
     * <p>前端发起申请 → EventBus 订阅 → ReActEngine 每个状态节点 emit → SSE 逐事件推送</p>
     */
    @Operation(summary = "SSE 启动小贷审批 ReAct 任务", description = "text/event-stream，逐事件推送 think/act/observe/finish")
    @PostMapping(value = "/loan/start", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter startLoanApproval(@RequestBody LoanApprovalStartRequest req) {
        SseEmitter emitter = new SseEmitter(/*timeout=*/ 10 * 60 * 1000L);
        String runId = UUID.randomUUID().toString().replace("-", "");

        // 订阅 ReActEventBus：runId 下所有事件 → SSE
        Consumer<ReActEvent> sseListener = evt -> {
            try {
                emitter.send(SseEmitter.event()
                        .name("react")
                        .data(Map.of(
                                "type", evt.getType(),
                                "traceId", evt.getTraceId(),
                                "iteration", evt.getIteration(),
                                "state", evt.getState() == null ? null : evt.getState().name(),
                                "payload", evt.getPayload(),
                                "timestamp", evt.getTimestamp() == null ? null : evt.getTimestamp().toString()
                        )));
            } catch (IOException e) {
                log.warn("[SSE] runId={} 推送失败，可能客户端已断开: {}", runId, e.getMessage());
            }
        };
        eventBus.subscribe(runId, sseListener);
        emitter.onCompletion(() -> eventBus.unsubscribe(runId, sseListener));
        emitter.onTimeout(() -> eventBus.unsubscribe(runId, sseListener));
        emitter.onError(ex -> eventBus.unsubscribe(runId, sseListener));

        reactEngine.start(runId, LOAN_APPROVAL_SYSTEM_PROMPT, buildUserQuestion(req));
        log.info("[SSE] runId={} 已启动，订阅 eventBus", runId);

        sseExecutor.submit(() -> {
            try {
                ReActState state = reactEngine.runUntilTerminal(runId);
                ReActEngine.RunState rs = reactEngine.getRun(runId);
                Map<String, Object> finalPayload = new java.util.HashMap<>();
                finalPayload.put("type", "run.final");
                finalPayload.put("traceId", runId);
                finalPayload.put("finalState", state.name());
                finalPayload.put("answer", rs != null && rs.getFinalAnswer() != null ? rs.getFinalAnswer() : "");
                finalPayload.put("hitl", rs != null ? rs.getHitlRequest() : null);
                emitter.send(SseEmitter.event().name("react").data(finalPayload));
                emitter.complete();
                eventBus.unsubscribe(runId, sseListener);
            } catch (Exception e) {
                log.error("[SSE] runId={} 执行异常", runId, e);
                // SSE 接口不能走 completeWithError：
                // 响应 Content-Type 已是 text/event-stream，全局异常处理器返回的 BaseResponse
                // 会因无法序列化为 SSE 而抛出 HttpMessageNotWritableException。
                // 正确做法：把错误作为一条 SSE 事件推送，再正常 complete()。
                try {
                    emitter.send(SseEmitter.event()
                            .name("react")
                            .data(Map.of(
                                    "type", "run.error",
                                    "traceId", runId,
                                    "error", e.getClass().getSimpleName() + ": " + e.getMessage()
                            )));
                } catch (IOException ioe) {
                    log.warn("[SSE] runId={} 推送错误事件失败: {}", runId, ioe.getMessage());
                }
                emitter.complete();
                eventBus.unsubscribe(runId, sseListener);
            }
        });
        return emitter;
    }

    @Operation(summary = "HITL 审批恢复")
    @PostMapping("/loan/hitl/resume")
    public Map<String, Object> resumeHitl(@RequestBody HitlResumeRequest req) {
        ReActEngine.RunState runState = reactEngine.resume(req.getRunId(), req.isApproved());
        // resume 后还需继续驱动循环到下一个 PAUSED/FINISHED
        sseExecutor.submit(() -> {
            try {
                ReActState state = reactEngine.runUntilTerminal(req.getRunId());
                log.info("[HitlResume] runId={} → finalState={}", req.getRunId(), state);
            } catch (Exception e) {
                log.error("[HitlResume] runId={} 执行异常", req.getRunId(), e);
            }
        });
        return Map.of("runId", req.getRunId(), "state", runState.getCurrentState().name());
    }

    @Operation(summary = "查询运行中任务状态")
    @GetMapping("/run/{runId}")
    public Map<String, Object> getRun(@PathVariable String runId) {
        ReActEngine.RunState rs = reactEngine.getRun(runId);
        if (rs == null) return Map.of("exist", false);
        return Map.of(
                "exist", true,
                "runId", rs.getRunId(),
                "state", rs.getCurrentState().name(),
                "hitl", rs.getHitlRequest(),
                "finalAnswer", rs.getFinalAnswer()
        );
    }

    @Operation(summary = "列出当前所有运行中任务")
    @GetMapping("/runs")
    public List<Map<String, Object>> listRuns() {
        return reactEngine.listRuns().stream().map(rs -> Map.of(
                "runId", (Object) rs.getRunId(),
                "state", (Object) rs.getCurrentState().name()
        )).toList();
    }

    private String buildUserQuestion(LoanApprovalStartRequest req) {
        return String.format("""
                请为以下借款人生成小额贷审批决策：
                
                申请人姓名：%s
                身份证号：%s
                手机号：%s
                申请金额：%d 元
                借款期限：%d 个月
                申请主体类型：%s（个人 / 企业）
                企业营业执照号：%s
                
                请按决策流程一步步执行，最终给出审批结论。""",
                req.getName(), req.getIdCard(), req.getMobile(),
                req.getRequestedAmount(), req.getTermMonths(),
                req.getApplicantType(), req.getLicenseNo());
    }

    /** 启动请求 DTO */
    public static class LoanApprovalStartRequest {
        private String name;
        private String idCard;
        private String mobile;
        private long requestedAmount;
        private int termMonths = 12;
        /** 个人 / 企业 */
        private String applicantType = "个人";
        private String licenseNo;
        // getter/setter 由 Lombok 承担，但为了明确，这里简化用 public field + @Data
        public String getName() { return name; }
        public String getIdCard() { return idCard; }
        public String getMobile() { return mobile; }
        public long getRequestedAmount() { return requestedAmount; }
        public int getTermMonths() { return termMonths; }
        public String getApplicantType() { return applicantType; }
        public String getLicenseNo() { return licenseNo; }
    }

    public static class HitlResumeRequest {
        private String runId;
        private boolean approved;
        public String getRunId() { return runId; }
        public boolean isApproved() { return approved; }
    }
}
