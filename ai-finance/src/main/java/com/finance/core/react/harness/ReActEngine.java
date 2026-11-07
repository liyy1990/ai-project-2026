package com.finance.core.react.harness;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.*;

/**
 * 生产级 ReAct 状态机主循环 —— 文章一~四章综合落地
 *
 * <p>彻底将模型的不确定性收敛到单个状态节点内部，
 * 状态流转、任务生命周期、系统调度全部由工程代码保证绝对确定性。</p>
 *
 * <h3>五态驱动循环</h3>
 * <pre>
 *  START ──→ PLANNING ──→ ACTING ──→ OBSERVING ──→ PLANNING (循环)
 *                │                                    │
 *                ├─ 超窗触发 ──→ SUMMARIZING ──→ PLANNING（滑动窗口+摘要后继续）
 *                ├─ 熔断触顶 ──→ ERROR
 *                ├─ 目标达成 ──→ FINISHED
 *                └─ 工具高风险 ──→ PAUSED（HITL 拦截）──→ 审批通过 ──→ ACTING
 * </pre>
 *
 * <h3>集成的工程化能力</h3>
 * <ul>
 *   <li>{@link CircuitBreaker} —— 最大迭代/全局超时/无效循环识别</li>
 *   <li>{@link ContextWindowManager} —— 滑动窗口 + 智能摘要</li>
 *   <li>{@link ToolExecutionPipeline} —— 参数校验/限流/超时/截断/审计</li>
 *   <li>{@link HitlApprovalInterceptor} —— 高风险操作 HITL 拦截</li>
 *   <li>{@link ReActCheckpointService} —— 状态快照持久化</li>
 * </ul>
 *
 * <p><b>当前实现</b>：PLANNING 状态通过 LLM 返回结构化工具调用（{tool, args} JSON），
 * 失败则降级为直接生成回复（无工具）。OBSERVING 结构化后喂回下一轮 PLANNING。
 * PAUSED 状态通过外部 {@link #resume(String, boolean)} 恢复。</p>
 */
@Slf4j
public class ReActEngine {

    private final DashScopeChatModel chatModel;
    private final List<ToolCallback> toolCallbacks;
    private final ToolExecutionPipeline pipeline;
    private final HitlApprovalInterceptor hitlInterceptor;
    private final ContextWindowManager contextManager;
    private final CircuitBreaker breaker;
    private final ReActCheckpointService checkpointService;
    private final ObjectMapper mapper = new ObjectMapper();

    /** 状态 → 事件回调（SSE 推送前端 / 审计表 / OTel） */
    private final java.util.function.Consumer<ReActEvent> eventEmitter;

    /** 执行中的 run（支持 resume） */
    private final Map<String, RunState> activeRuns = new java.util.concurrent.ConcurrentHashMap<>();

    public ReActEngine(DashScopeChatModel chatModel,
                       List<ToolCallback> toolCallbacks,
                       ToolExecutionPipeline pipeline,
                       HitlApprovalInterceptor hitlInterceptor,
                       ContextWindowManager contextManager,
                       CircuitBreaker breaker,
                       ReActCheckpointService checkpointService,
                       java.util.function.Consumer<ReActEvent> eventEmitter) {
        this.chatModel = chatModel;
        this.toolCallbacks = toolCallbacks == null ? List.of() : toolCallbacks;
        this.pipeline = pipeline;
        this.hitlInterceptor = hitlInterceptor;
        this.contextManager = contextManager;
        this.breaker = breaker;
        this.checkpointService = checkpointService;
        this.eventEmitter = eventEmitter != null ? eventEmitter : e -> {};
    }

    /** 启动一轮 ReAct 任务 */
    public RunState start(String runId, String systemPrompt, String userQuestion) {
        List<Message> messages = new ArrayList<>();
        messages.add(new SystemMessage(buildFullSystemPrompt(systemPrompt)));
        messages.add(new UserMessage(userQuestion));

        RunState state = new RunState(runId, messages);
        activeRuns.put(runId, state);
        emit(ReActEvent.of("run.started", runId, 0, ReActState.PLANNING,
                Map.of("userQuestion", userQuestion)));
        checkpointService.save(runId, ReActState.PLANNING, messages);
        return state;
    }

    /**
     * 驱动循环直到 FINISHED / ERROR / PAUSED
     *
     * @return 最终状态；若 PAUSED 则需外部 resume
     */
    public ReActState runUntilTerminal(String runId) {
        RunState state = activeRuns.get(runId);
        if (state == null) throw new IllegalStateException("runId 不存在: " + runId);

        while (state.currentState != ReActState.FINISHED
                && state.currentState != ReActState.ERROR
                && state.currentState != ReActState.PAUSED) {
            breaker.tick(); // 熔断检查

            try {
                switch (state.currentState) {
                    case PLANNING -> doPlanning(state);
                    case ACTING -> doActing(state);
                    case OBSERVING -> doObserving(state);
                    case SUMMARIZING -> doSummarizing(state);
                    default -> throw new IllegalStateException("非法状态: " + state.currentState);
                }
            } catch (CircuitBreaker.MaxTurnsExceededException | CircuitBreaker.TaskTimeoutException
                    | CircuitBreaker.StuckLoopException e) {
                // 文章 2.2：熔断触发，强制 ERROR
                state.currentState = ReActState.ERROR;
                state.finalAnswer = "任务被强制终止（" + e.getMessage() + "）";
                emit(ReActEvent.of("run.finished", runId, breaker.getIteration(), ReActState.ERROR,
                        Map.of("error", e.getMessage())));
                break;
            } catch (Exception e) {
                // 文章 2.3：异常结构化 → 追加为 Observation → 回到 PLANNING 让 LLM 自主纠错
                log.warn("[ReActEngine] {} 轮异常，回传 LLM 纠错: {}", breaker.getIteration(), e.getMessage());
                state.messages.add(new UserMessage(
                        "【系统异常提示】" + e.getMessage()
                                + "。请基于此错误重新规划下一步行动（修正参数 / 换工具 / 告知用户）。"));
                state.currentState = ReActState.PLANNING;
            }
            checkpointService.save(runId, state.currentState, state.messages);
        }
        return state.currentState;
    }

    /** 外部 HITL 审批通过后恢复执行 */
    public RunState resume(String runId, boolean approved) {
        RunState state = activeRuns.get(runId);
        if (state == null) throw new IllegalStateException("runId 不存在: " + runId);
        if (state.currentState != ReActState.PAUSED) {
            throw new IllegalStateException("当前状态非 PAUSED，无法 resume: " + state.currentState);
        }
        String hitlDecision = approved
                ? "【HITL 审批通过】继续执行原工具调用。"
                : "【HITL 审批拒绝】已取消原高风险工具调用，请调整方案或告知用户无法执行。";
        state.messages.add(new UserMessage(hitlDecision));
        state.currentState = ReActState.PLANNING;
        emit(ReActEvent.of("run.resumed", runId, breaker.getIteration(), ReActState.PLANNING,
                Map.of("approved", approved)));
        return state;
    }

    // ===== 五态实现 =====

    private void doPlanning(RunState state) {
        emit(ReActEvent.of("think.created", state.runId, breaker.getIteration(),
                ReActState.PLANNING, Map.of()));
        List<Message> slim = contextManager.apply(state.messages);
        Prompt prompt = new Prompt(slim);
        ChatResponse resp = chatModel.call(prompt);
        AssistantMessage assistantMsg = resp.getResult().getOutput();
        String raw = assistantMsg.getText() == null ? "" : assistantMsg.getText();

        // 解析 LLM 返回：期望 JSON {"tool":"xxx","args":{...}}；也可能是直接自然语言回复
        ToolCall toolCall = tryParseToolCall(raw);
        if (toolCall != null) {
            emit(ReActEvent.of("tool.call.created", state.runId, breaker.getIteration(),
                    ReActState.PLANNING, Map.of("tool", toolCall.tool, "args", toolCall.args)));
            state.messages.add(new AssistantMessage(raw));
            state.currentState = ReActState.ACTING;
            state.pendingTool = toolCall;
        } else {
            // LLM 直接给出最终答案（无工具调用意图）
            state.finalAnswer = raw;
            state.currentState = ReActState.FINISHED;
            state.messages.add(new AssistantMessage(raw));
            emit(ReActEvent.of("run.finished", state.runId, breaker.getIteration(),
                    ReActState.FINISHED, Map.of("answer", raw)));
        }
    }

    private void doActing(RunState state) {
        ToolCall call = state.pendingTool;
        if (call == null) throw new IllegalStateException("pendingTool 为空");

        // 3.2 HITL 拦截
        HitlApprovalInterceptor.HitlRequest hitl = hitlInterceptor.intercept(call.tool, call.args);
        if (hitl != null) {
            state.hitlRequest = hitl;
            state.currentState = ReActState.PAUSED;
            emit(ReActEvent.of("run.paused.hitl", state.runId, breaker.getIteration(),
                    ReActState.PAUSED, Map.of("hitl", hitl)));
            return;
        }

        // 3.3 工具查找
        ToolCallback cb = findTool(call.tool);
        if (cb == null) {
            state.lastToolResult = ToolExecutionPipeline.ToolResult.error(
                    "未注册工具: " + call.tool, 0);
            state.currentState = ReActState.OBSERVING;
            return;
        }

        // 无效循环检测
        String signature = call.tool + "(" + call.args + ")";
        breaker.checkStuck(signature);

        // 执行
        emit(ReActEvent.of("tool.call.running", state.runId, breaker.getIteration(),
                ReActState.ACTING, Map.of("tool", call.tool)));
        ToolExecutionPipeline.AuditSink sink = (tool, args, result, costMs, success, err) ->
                emit(ReActEvent.of("tool.call.finished", state.runId, breaker.getIteration(),
                        ReActState.ACTING,
                        Map.of("tool", tool, "args", args, "result", result, "costMs", costMs,
                                "success", success)));
        state.lastToolResult = pipeline.execute(call.tool, cb, call.args, sink);
        state.currentState = ReActState.OBSERVING;
    }

    private void doObserving(RunState state) {
        ToolExecutionPipeline.ToolResult result = state.lastToolResult;
        if (result == null) { state.currentState = ReActState.PLANNING; return; }

        if (result.isSuccess()) {
            state.messages.add(new UserMessage(
                    "【工具执行结果】tool=" + state.pendingTool.tool + "\nresult=" + result.getResult()));
        } else {
            // 文章 2.3：异常结构化 → 喂回 PLANNING 让 LLM 自主纠错
            state.messages.add(new UserMessage(
                    "【工具执行失败】tool=" + state.pendingTool.tool
                            + "\nerror=" + result.getError()
                            + "\n请重新规划下一步（修正参数 / 换工具 / 告知用户无法执行）。"));
        }
        state.currentState = ReActState.PLANNING;
        emit(ReActEvent.of("artifact.created", state.runId, breaker.getIteration(),
                ReActState.OBSERVING, Map.of("result", result.getResult())));
    }

    private void doSummarizing(RunState state) {
        // 滑动窗口 + 摘要已在 ContextWindowManager.apply() 里自动触发
        List<Message> slim = contextManager.apply(state.messages);
        state.messages = slim;
        state.currentState = ReActState.PLANNING;
        emit(ReActEvent.of("summarizing.done", state.runId, breaker.getIteration(),
                ReActState.SUMMARIZING, Map.of()));
    }

    // ===== 辅助 =====

    private String buildFullSystemPrompt(String businessPrompt) {
        StringBuilder sb = new StringBuilder();
        sb.append("你是生产级 ReAct 智能体。\n");
        sb.append("可用工具列表：\n");
        for (ToolCallback cb : toolCallbacks) {
            ToolDefinition def = cb.getToolDefinition();
            sb.append("- ").append(def.name()).append(": ").append(def.description()).append("\n");
        }
        sb.append("\n调用工具时请严格返回 JSON：{\"tool\":\"工具名\",\"args\":{参数键值对}}\n");
        sb.append("如果不需要工具直接回答用户，返回自然语言即可。\n");
        sb.append("\n=== 业务指令 ===\n").append(businessPrompt == null ? "" : businessPrompt);
        return sb.toString();
    }

    /** 尝试从 LLM 输出中解析 JSON 工具调用；失败返回 null 视为直接回答 */
    private ToolCall tryParseToolCall(String raw) {
        if (raw == null || raw.isBlank()) return null;
        // 容错：先剥离可能的 ```json 包裹
        String cleaned = raw.trim();
        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start < 0 || end < 0 || end <= start) return null;
        String json = cleaned.substring(start, end + 1);
        try {
            Map<String, Object> map = mapper.readValue(json,
                    new TypeReference<Map<String, Object>>() {});
            if (map.containsKey("tool") && map.containsKey("args")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> args = (Map<String, Object>) map.get("args");
                return new ToolCall(String.valueOf(map.get("tool")), args);
            }
        } catch (Exception ignored) { /* 非 JSON 直接回答 */ }
        return null;
    }

    private ToolCallback findTool(String name) {
        for (ToolCallback cb : toolCallbacks) {
            if (cb.getToolDefinition().name().equals(name)) return cb;
        }
        return null;
    }

    /** Spring AI ToolCallback 实现类（MethodToolCallbackProvider 注册的 Bean）上有 execute(Map) 方法 */
    private java.lang.reflect.Method findExecuteMethod(ToolCallback cb) {
        for (java.lang.reflect.Method m : cb.getClass().getMethods()) {
            if (m.getName().equals("execute") && m.getParameterCount() == 1
                    && m.getParameterTypes()[0] == java.util.Map.class) {
                m.setAccessible(true);
                return m;
            }
        }
        throw new IllegalStateException(
                "无法定位 ToolCallback.execute(Map) 方法，请检查 @Tool Bean 是否通过 methodTools 注册: "
                        + cb.getClass().getName());
    }

    private void emit(ReActEvent e) { eventEmitter.accept(e); }

    public RunState getRun(String runId) { return activeRuns.get(runId); }
    public Collection<RunState> listRuns() { return activeRuns.values(); }
    public void removeRun(String runId) { activeRuns.remove(runId); }

    /** ReActEngine 内部运行时状态（贯穿五态） */
    @lombok.Data
    public static class RunState {
        private final String runId;
        private List<Message> messages; // 非 final，支持滑动窗口替换
        private ReActState currentState = ReActState.PLANNING;
        private ToolCall pendingTool;
        private ToolExecutionPipeline.ToolResult lastToolResult;
        private HitlApprovalInterceptor.HitlRequest hitlRequest;
        private String finalAnswer;

        public RunState(String runId, List<Message> messages) {
            this.runId = runId;
            this.messages = messages;
        }
    }

    @lombok.Data
    @lombok.AllArgsConstructor
    public static class ToolCall {
        private String tool;
        private Map<String, Object> args;
    }
}
