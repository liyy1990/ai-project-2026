package com.agent.controller.recruitment;

import com.agent.common.constant.ApplicationConstant;
import com.agent.common.enums.RecruitmentNode;
import com.agent.common.enums.ResumeStatusEnum;
import com.agent.common.utils.BaseResponse;
import com.agent.common.utils.RedisService;
import com.agent.controller.recruitment.service.RecruitmentService;
import com.agent.controller.recruitment.service.ResumeVectorService;
import com.agent.pojo.dto.InterruptionSession;
import com.agent.pojo.req.*;
import com.ai.enums.ErrorTypeEnum;
import com.ai.utils.BusinessException;
import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.action.InterruptionMetadata;
import com.alibaba.cloud.ai.graph.state.StateSnapshot;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBucket;
import org.redisson.api.RMap;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;

import static com.agent.common.enums.ApproveEnum.PASS;
import static com.agent.common.enums.ApproveEnum.REJECT;
import static com.agent.common.enums.RecruitmentNode.*;
import static com.agent.common.enums.RedisEnums.APPROVE_REJECTED;

@Slf4j
@RestController
@RequestMapping(ApplicationConstant.API_VERSION + "/recruitment")
@Tag(name = "RecruitmentController", description = "HR招聘全流程接口")
public class RecruitmentController {

    @Autowired
    private RedisService redisService;

    @Autowired
    private RecruitmentService recruitmentService;

    @Autowired
    private ResumeVectorService resumeVectorService;

    @Autowired(required = false)
    @Qualifier("redissonClientForCheckpoint")
    private RedissonClient redissonClient;

    private final CompiledGraph compiledGraph;


    public RecruitmentController(
            @Qualifier("hrRecruitmentGraph") CompiledGraph compiledGraph) {
        this.compiledGraph = compiledGraph;
    }



    @PostMapping(value = "/start",produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @Operation(summary = "启动招聘流程", description = "传入简历文件ID（向量库）或简历文本 + 目标岗位，启动 HR 招聘工作流")
    public SseEmitter startSEE(@RequestBody RecruitmentStartRequest req) {

        boolean hasResumeFile = req.getResumeFileId() != null && !req.getResumeFileId().isBlank();
        boolean hasResumeText = req.getResumeText() != null && !req.getResumeText().isBlank();
        if ((!hasResumeFile && !hasResumeText)
                || req.getTargetPosition() == null || req.getTargetPosition().isBlank()) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "简历文件（或简历文本）与目标岗位不能为空");
        }
        if (hasResumeFile) {
            log.info("[HR招聘全流程][启动] 简历来源=向量库 fileId={} fileName={}",
                    req.getResumeFileId(), req.getResumeFileName());
        } else {
            log.info("[HR招聘全流程][启动] 简历来源=直接传入文本，长度={}", req.getResumeText().length());
        }
        SseEmitter emitter = new SseEmitter(180 * 1000L);// 3分钟超时

        List<String> completedNodes = new CopyOnWriteArrayList<>();
        // 是否已命中 HITL 中断：命中后流结束属于"暂停"而不是"流程完成"，不能再推 complete
        java.util.concurrent.atomic.AtomicBoolean interrupted = new java.util.concurrent.atomic.AtomicBoolean(false);

        Map<String, Object> inputState = recruitmentService.buildInputState(req);
        String threadId = "recruitment-sse-" + req.getCandidateName()+  "-" +System.currentTimeMillis();
        RunnableConfig config = RunnableConfig.builder().threadId(threadId).build();

        new Thread(() -> {
            try {
                compiledGraph.stream(inputState, config)
                        .doOnNext(event -> {
                            log.info("📦 流式节点输出: " + event);
                            Map<String, Object> output = new HashMap<>();
                            output.put("node", threadId);
                            output.put("threadId", threadId);
                            if (event instanceof InterruptionMetadata data) {
                                interrupted.set(true);
                                output.put("type", "interruption");
                                output.put("node", data.node());
                                output.put("metadata", data.metadata());
                                String questions = data.state().value("interview_questions")
                                        .map(Object::toString).orElse("");
                                if (!questions.isEmpty()) output.put("interviewQuestions", questions);
                                // 关键：将中断会话保存到 Redis，前端收到中断事件后调 /status 才能拿到业务字段
                                try {
                                    redisService.saveInterruption(threadId, data);
                                } catch (Exception saveEx) {
                                    log.error("[HR招聘全流程][SSE] 保存中断会话失败 threadId={}", threadId, saveEx);
                                }
                            } else {
                                output.put("type", "node");
                                output.put("node", event.node());
                                completedNodes.add(event.node());
                            }
                            output.put("completedNodes", new ArrayList<>(completedNodes));

                            // 发送失败（客户端断开等）直接结束流，避免向已完成的 emitter 继续写入
                            if (!sendSseEvent(emitter, output)) {
                                throw new RuntimeException("SSE 客户端连接已断开，终止后续推送 threadId=" + threadId);
                            }
                        }).doOnComplete(() -> {
                            if (interrupted.get()) {
                                // 命中 HITL：图已挂起等待人工输入，此处只结束 SSE 连接，
                                // 不发送 complete（否则前端会把暂停误判为流程走完并跳到最终结果）
                                log.info("[HR招聘全流程][SSE] 流程已中断，等待人工操作 threadId={}", threadId);
                                emitter.complete();
                                return;
                            }
                            Map<String, Object> finalData = new HashMap<>();
                            finalData.put("type", "complete");
                            finalData.put("threadId", threadId);
                            finalData.put("completedNodes", new ArrayList<>(completedNodes));
                            enrichWithStateData(finalData, config);
                            if (sendSseEvent(emitter, finalData)) {
                                emitter.complete();
                            }
                        }).doOnError(emitter::completeWithError)
                        .blockLast();
            }catch (Exception e){
                log.error("[HR招聘全流程][SSE] 流程执行异常 threadId={}", threadId, e);
                Map<String, Object> errorData = new HashMap<>();
                errorData.put("type", "error");
                // 部分异常（如 NullPointerException）getMessage() 为 null，SSE data 中的 message 必须有值
                String message = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
                errorData.put("message", message);
                // emitter 可能已 completeWithError，再次发送会抛 IllegalStateException，忽略即可
                sendSseEvent(emitter, errorData);
                emitter.completeWithError(e);
            }
        },"recruitment-sse-thread-"+threadId).start();
        return emitter;
    }

    /**
     * 安全地向 SseEmitter 推送一帧 "event" 数据。
     * <p>客户端断连、emitter 已完成/已出错时 send 会抛 IOException 或 IllegalStateException，
     * 这里统一兜底并返回 false，避免异常逃逸到工作线程导致线程死亡。</p>
     *
     * @return true=发送成功；false=发送失败，调用方应终止后续推送
     */
    private boolean sendSseEvent(SseEmitter emitter, Map<String, Object> data) {
        try {
            emitter.send(SseEmitter.event().name("event").data(data));
            return true;
        } catch (IOException | IllegalStateException e) {
            log.warn("[HR招聘全流程][SSE] 事件推送失败，连接可能已关闭: {}", e.getMessage());
            return false;
        } catch (Exception e) {
            log.warn("[HR招聘全流程][SSE] 事件推送发生未知异常", e);
            return false;
        }
    }

    @GetMapping("/resumeFiles")
    @Operation(summary = "可选的简历文件列表", description = "返回知识库中已入库的简历文件（file_type=02），供用户手动选择作为招聘流程输入")
    public BaseResponse<List<Map<String, Object>>> resumeFiles() {
        return BaseResponse.success(ErrorTypeEnum.SUCCESS, resumeVectorService.listResumeFiles());
    }

    @PostMapping("/approveScore")
    @Operation(summary = "评分汇总确认", description = "评分汇总后HR确认评分结果，恢复工作流")
    public BaseResponse approveScore(@RequestBody RecruitmentApproveRequest req) {

        String threadId = req.getThreadId();
        assertStageMatch(threadId, SCORE_APPROVAL.getNode());

        String approveResult = req.getApproveResult();
        // 参数校验
        if (approveResult == null || approveResult.isBlank()
        || (!approveResult.equals("pass") && !approveResult.equals("reject") && !approveResult.equals("skip"))) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "请求参数错误！！");
        }

        String approvalOpinion = req.getApprovalOpinion();

        log.info("[HR招聘全流程][评分汇总确认] threadId={}, approveResult={}, approvalOpinion={}",
                threadId, approveResult, approvalOpinion);

        RunnableConfig config = RunnableConfig.builder().threadId(threadId).build();
        List<NodeOutput> outputs = new ArrayList<>();
        try {
            Map<String, Object> update = new LinkedHashMap<>();
            update.put("approve_result", approveResult);
            update.put("approval_opinion", approvalOpinion);
            // 更新状态
            RunnableConfig resumeConfig = compiledGraph.updateState(config, update).withResume();
            compiledGraph.stream(Map.of(), resumeConfig).toIterable().forEach(outputs::add);
        } catch (Exception e) {
            log.error("[HR招聘全流程][评分汇总确认] 恢复失败 threadId={}", threadId, e);
            throw new BusinessException(ErrorTypeEnum.SYSTEM_ERROR, "恢复执行异常: " + e.getMessage());
        }

        return buildResult(outputs, config, null);
    }

    @PostMapping("/submitAnswer")
    @Operation(summary = "候选人提交笔试答案", description = "候选人提交笔试答案后恢复工作流，执行评分→面试→Offer生成")
    public BaseResponse submitAnswer(@RequestBody SubmitAnswerRequest req) {
        String threadId = req.getThreadId();
        assertStageMatch(threadId, CANDIDATE_SUBMIT.getNode());

        if (req.getAnswers() == null || req.getAnswers().isBlank()) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "笔试答案不能为空");
        }

        log.info("[HR招聘全流程][候选人提交笔试答案] threadId={}", threadId);

        RunnableConfig config = RunnableConfig.builder().threadId(threadId).build();
        Map<String, Object> update = new LinkedHashMap<>();
        update.put("candidate_status", "submitted");
        update.put("candidate_answers", req.getAnswers());

        List<NodeOutput> outputs = new ArrayList<>();
        try {
            RunnableConfig updated = compiledGraph.updateState(config, update);
            RunnableConfig resumeConfig = updated.withResume();
            compiledGraph.stream(Map.of(), resumeConfig).toIterable().forEach(outputs::add);
        } catch (Exception e) {
            log.error("[HR招聘全流程][候选人提交笔试答案] 提交答案恢复失败 threadId={}", threadId, e);
            throw new BusinessException(ErrorTypeEnum.SYSTEM_ERROR, "恢复执行异常: " + e.getMessage());
        }

        return buildResult(outputs, config, null);
    }

    @PostMapping("/firstInterview")
    @Operation(summary = "一面结果审批", description = "一面后提交面试结果，恢复工作流")
    public BaseResponse firstInterview(@RequestBody RecruitmentApproveRequest req) {
        String threadId = req.getThreadId();
        assertStageMatch(threadId, FIRST_INTERVIEW.getNode());

        String approveResult = req.getApproveResult();
        if (approveResult == null || approveResult.isBlank()
        || (!approveResult.equals(PASS.getCode()) && !approveResult.equals(REJECT.getCode()))) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "审批结果参数错误！！");
        }
        String approvalOpinion = req.getApprovalOpinion();

        log.info("[HR招聘全流程][一面结果审批] threadId={}, approveResult={}, approvalOpinion={}",
                threadId, approveResult, approvalOpinion);

        RunnableConfig config = RunnableConfig.builder().threadId(threadId).build();
        List<NodeOutput> outputs = new ArrayList<>();
        try {
            Map<String, Object> update = new LinkedHashMap<>();
            update.put("first_decision", approveResult);
            update.put("first_comment", approvalOpinion);

            RunnableConfig resumeConfig = compiledGraph.updateState(config, update).withResume();
            compiledGraph.stream(Map.of(), resumeConfig).toIterable().forEach(outputs::add);
        } catch (Exception e) {
            log.error("[招聘流程] 一面结果审批恢复失败 threadId={}", threadId, e);
            throw new BusinessException(ErrorTypeEnum.SYSTEM_ERROR, "恢复执行异常: " + e.getMessage());
        }

        return buildResult(outputs, config, null);
    }

    @PostMapping("/secondInterview")
    @Operation(summary = "二面结果审批", description = "二面后提交面试结果，恢复工作流")
    public BaseResponse secondInterview(@RequestBody RecruitmentApproveRequest req) {
        String threadId = req.getThreadId();
        assertStageMatch(threadId, SECOND_INTERVIEW.getNode());

        String approveResult = req.getApproveResult();
        if (approveResult == null || approveResult.isBlank()
        || (!approveResult.equals(PASS.getCode()) && !approveResult.equals(REJECT.getCode()))) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "审批结果参数错误");
        }
        String approvalOpinion = req.getApprovalOpinion();
        log.info("[HR招聘全流程][二面结果审批] threadId={}, approveResult={}, approvalOpinion={}",
                threadId, approveResult, approvalOpinion);
        RunnableConfig config = RunnableConfig.builder().threadId(threadId).build();
        List<NodeOutput> outputs = new ArrayList<>();
        try {
            Map<String, Object> update = new LinkedHashMap<>();
            update.put("second_decision", approveResult);
            update.put("second_comment", approvalOpinion);

            RunnableConfig resumeConfig = compiledGraph.updateState(config, update).withResume();
            compiledGraph.stream(Map.of(), resumeConfig).toIterable().forEach(outputs::add);
        } catch (Exception e) {
            log.error("[HR招聘全流程][二面结果审批] 二面结果审批恢复失败 threadId={}", threadId, e);
            throw new BusinessException(ErrorTypeEnum.SYSTEM_ERROR, "恢复执行异常: " + e.getMessage());
        }

        return buildResult(outputs, config, null);
    }

    @PostMapping("/hrInterview")
    @Operation(summary = "HR面结果审批", description = "HR面试后提交面试结果，恢复工作流")
    public BaseResponse hrInterview(@RequestBody RecruitmentApproveRequest req) {
        String threadId = req.getThreadId();
        assertStageMatch(threadId, HR_INTERVIEW.getNode());

        String approveResult = req.getApproveResult();
        if (approveResult == null || approveResult.isBlank()
                || (!approveResult.equals(PASS.getCode()) && !approveResult.equals(REJECT.getCode()))) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "审批结果参数错误");
        }
        String approvalOpinion = req.getApprovalOpinion();
        log.info("[HR招聘全流程][HR面结果审批] threadId={}, approveResult={}, approvalOpinion={}",
                threadId, approveResult, approvalOpinion);

        RunnableConfig config = RunnableConfig.builder().threadId(threadId).build();
        List<NodeOutput> outputs = new ArrayList<>();
        try {
            Map<String, Object> update = new LinkedHashMap<>();
            update.put("hr_decision", approveResult);
            update.put("hr_comment", approvalOpinion);

            RunnableConfig resumeConfig = compiledGraph.updateState(config, update).withResume();
            compiledGraph.stream(Map.of(), resumeConfig).toIterable().forEach(outputs::add);
        } catch (Exception e) {
            log.error("[HR招聘全流程][HR面结果审批] HR面结果审批恢复失败 threadId={}", threadId, e);
            throw new BusinessException(ErrorTypeEnum.SYSTEM_ERROR, "恢复执行异常: " + e.getMessage());
        }
        return buildResult(outputs, config, null);
    }

    @PostMapping("/backgroundDecision")
    @Operation(summary = "背景调查决策", description = "背景调查后提交决策结果，恢复工作流")
    public BaseResponse backgroundDecision(@RequestBody RecruitmentApproveRequest req) {
        String threadId = req.getThreadId();
        assertStageMatch(threadId, BACKGROUND_DECISION.getNode());

        String approveResult = req.getApproveResult();
        if (approveResult == null || approveResult.isBlank()
                || (!approveResult.equals(PASS.getCode()) && !approveResult.equals(REJECT.getCode()))) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "审批结果参数错误");
        }

        String approvalOpinion = req.getApprovalOpinion();
        log.info("[HR招聘全流程][背景调查决策] threadId={}, approveResult={}, approvalOpinion={}",
                threadId, approveResult, approvalOpinion);

        RunnableConfig config = RunnableConfig.builder().threadId(threadId).build();
        List<NodeOutput> outputs = new ArrayList<>();
        try {
            Map<String, Object> update = new LinkedHashMap<>();
            update.put("bg_decision", approveResult);
            update.put("bg_comment", approvalOpinion);

            RunnableConfig resumeConfig = compiledGraph.updateState(config, update).withResume();
            compiledGraph.stream(Map.of(), resumeConfig).toIterable().forEach(outputs::add);
        } catch (Exception e) {
            log.error("[HR招聘全流程][背景调查决策] 背景调查决策恢复失败 threadId={}", threadId, e);
            throw new BusinessException(ErrorTypeEnum.SYSTEM_ERROR, "恢复执行异常: " + e.getMessage());
        }

        return buildResult(outputs, config, null);
    }

    @PostMapping("/approveOffer")
    @Operation(summary = "HR审批Offer", description = "HR审批通过Offer后恢复工作流，发送Offer通知")
    public BaseResponse<Map<String, Object>> approveOffer(@RequestBody ApproveOfferRequest req) {
        String threadId = req.getThreadId();
        assertStageMatch(threadId, OFFER_APPROVAL.getNode());

        log.info("[HR招聘全流程][HR审批Offer] HR审批Offer threadId={}", threadId);
        String offerText = req.getOfferText();
        if (offerText == null || offerText.isBlank()) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "Offer文本不能为空");
        }

        RunnableConfig config = RunnableConfig.builder().threadId(threadId).build();
        List<NodeOutput> outputs = new ArrayList<>();
        try {
            Map<String, Object> update = new LinkedHashMap<>();
            update.put("offer_approved", true);
            update.put("offer_content", offerText);

            RunnableConfig updated = compiledGraph.updateState(config, update);
            RunnableConfig resumeConfig = updated.withResume();
            compiledGraph.stream(Map.of(), resumeConfig).toIterable().forEach(outputs::add);
        } catch (Exception e) {
            log.error("[HR招聘全流程][HR审批Offer] HR审批Offer文本恢复失败 threadId={}", threadId, e);
            throw new BusinessException(ErrorTypeEnum.SYSTEM_ERROR, "恢复执行异常: " + e.getMessage());
        }

        return buildResult(outputs, config, null);
    }

    @PostMapping("/reject")
    @Operation(summary = "审批拒绝", description = "根据当前中断节点分流：评分拒绝/Offer拒绝，服务端终止流程")
    public BaseResponse<Map<String, Object>> reject(@RequestBody RecruitmentApproveRequest req) {
        String threadId = req.getThreadId();
        String approvalOpinion = req.getApprovalOpinion();
        if (approvalOpinion == null || approvalOpinion.isBlank()) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR, "拒绝时审批意见不能为空");
        }
        InterruptionSession meta = redisService.getInterruption(threadId);
        if (meta == null) {
            throw new BusinessException(ErrorTypeEnum.NOT_FOUND_ERROR, "未找到中断会话: " + threadId);
        }

        String node = meta.getNode();
        String stage = req.getStage();
        log.info("[HR招聘全流程][审批拒绝] threadId={}, 节点={}, stage={}, 原因={}", threadId, node, stage, approvalOpinion);

        RunnableConfig config = RunnableConfig.builder().threadId(threadId).build();
        try {
            compiledGraph.updateState(config, Map.of(
                    "rejection_reason", approvalOpinion,
                    "approve_result", REJECT.getCode(),
                    "stage", stage));
        } catch (Exception e) {
            log.warn("[HR招聘全流程][审批拒绝] 更新拒绝状态失败 threadId={}", threadId, e);
        }
        redisService.clearInterruption(threadId);
        redisService.set(APPROVE_REJECTED, threadId, approvalOpinion);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("threadId", threadId);
        data.put("status", ResumeStatusEnum.REJECTED.getCode());
        data.put("stage", stage);
        data.put("approval_opinion", approvalOpinion);
        data.put("message", "HR 已在 " + RecruitmentNode.getByNode(stage).getNodeDesc() + " 阶段拒绝该候选人，流程终止");
        return BaseResponse.success(ErrorTypeEnum.SUCCESS, data);
    }

    @PostMapping("/status")
    @Operation(summary = "查询当前流程状态", description = "返回 interrupted/done/rejected 三态及业务上下文")
    public BaseResponse status(@RequestParam("threadId") String threadId) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("threadId", threadId);

        String rejectReason = redisService.get(APPROVE_REJECTED, threadId, String.class);
        if (rejectReason != null) {
            data.put("status", "rejected");
            data.put("reason", rejectReason);
            return BaseResponse.success(ErrorTypeEnum.SUCCESS, data);
        }

        InterruptionSession meta = redisService.getInterruption(threadId);
        if (meta != null) {
            data.put("status", "interrupted");
            data.put("node", meta.getNode());
            data.put("message", meta.getMessage() != null ? meta.getMessage() : "");
            fillInterruptedData(meta, data);
            return BaseResponse.success(ErrorTypeEnum.SUCCESS, data);
        }
        data.put("status", "unknown");
        data.put("message", "未找到该线程的活跃会话，可能已完成或不存在");
        return BaseResponse.success(ErrorTypeEnum.SUCCESS, data);
    }

    // ==================== 时间旅行（参考 HrRecruitmentDemoController#replayFromCheckpoint，fork 新线程零污染）====================

    /**
     * 从 getStateHistory 提取最终状态数据，丰富响应
     * 解决：前端看不到 finalDecision/rejectionMessage 等关键信息
     */
    private void enrichWithStateData(Map<String, Object> response, RunnableConfig config) {
        try {
            Collection<StateSnapshot> snapshots = compiledGraph.getStateHistory(config);
            if (snapshots == null || snapshots.isEmpty()) return;

            // 遍历所有快照，取数据最丰富的那个（通常是最后的）
            Map<String, Object> bestStateMap = null;
            int bestSize = 0;

            for (StateSnapshot snapshot : snapshots) {
                Object stateObj = snapshot.state();
                Map<String, Object> stateMap = new HashMap<>();

                if (stateObj instanceof OverAllState overAllState) {
                    // 从 OverAllState 提取关键字段
                    for (String key : List.of(
                            "finalDecision", "rejectionMessage", "candidateName", "targetPosition",
                            "scoreGrade", "answer_grade", "answer_feedback", "answer_score",
                            "score_pass", "offer_content", "score_summary",
                            "hr_result", "tech_result", "final_result", "screeningResult",
                            "resumeInfo", "interview_questions", "bg_decision",
                            // 流程末端真实写入的状态 key（Offer / 拒绝通知节点）
                            "final_decision", "rejectMsg", "offerMsg"
                    )) {
                        overAllState.value(key).ifPresent(v -> stateMap.put(key, v.toString()));
                    }
                } else if (stateObj instanceof Map<?, ?> rawMap) {
                    for (Map.Entry<?, ?> entry : rawMap.entrySet()) {
                        if (entry.getKey() != null && entry.getValue() != null) {
                            stateMap.put(entry.getKey().toString(), entry.getValue().toString());
                        }
                    }
                }

                if (stateMap.size() > bestSize) {
                    bestStateMap = stateMap;
                    bestSize = stateMap.size();
                }
            }

            if (bestStateMap != null) {
                // 将关键字段写入响应（仅写入响应中还不存在的）
                for (String key : List.of(
                        "finalDecision", "rejectionMessage", "candidateName", "targetPosition",
                        "scoreGrade", "answer_grade", "answer_feedback", "answer_score",
                        "score_pass", "offer_content", "score_summary",
                        "hr_result", "tech_result", "final_result", "screeningResult",
                        "resumeInfo", "interview_questions", "bg_decision",
                        "final_decision", "rejectMsg", "offerMsg"
                )) {
                    String val = (String) bestStateMap.get(key);
                    if (val != null && !val.isEmpty() && !response.containsKey(key)) {
                        response.put(key, val);
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("[enrichWithStateData] 状态提取失败: " + e.getMessage());
        }
    }

    // ==================== 时间旅行：Checkpoint 级恢复（框架原生 getStateHistory + replay）====================

    /**
     * 查询指定线程的完整 checkpoint 历史快照列表
     *
     * <p>返回每个快照的：index、node、next、checkpointId、state.data（不包含 Store 等不可序列化字段）。
     * 前端可据此按节点分组展示多版快照，供用户选择具体版本执行时间旅行。</p>
     */
    @GetMapping("/checkpoint/history")
    @Operation(summary = "查询checkpoint历史", description = "时间旅行：返回线程所有快照，供用户选择具体checkpointId重放")
    public BaseResponse<Map<String, Object>> getStateHistory(@RequestParam String threadId) {
        String normalized = normalizeThreadId(threadId);
        RunnableConfig config = RunnableConfig.builder().threadId(normalized).build();

        Collection<StateSnapshot> history;
        try {
            history = compiledGraph.getStateHistory(config);
            log.info("[HR招聘][checkpoint/history] getStateHistory({}) size={}", normalized, history.size());
        } catch (Exception e) {
            log.error("[HR招聘][checkpoint/history] 获取快照历史失败 threadId={}", normalized, e);
            throw new BusinessException(ErrorTypeEnum.SYSTEM_ERROR, "获取状态历史失败: " + e.getMessage());
        }

        List<Map<String, Object>> snapshots = new ArrayList<>();
        long idx = 0;
        String candidateName = "";
        String targetPosition = "";
        String latestNode = null;
        String latestNext = null;
        for (StateSnapshot snapshot : history) {
            try {
                Map<String, Object> snap = new LinkedHashMap<>();
                snap.put("index", idx++);
                snap.put("node", snapshot.node());
                snap.put("next", snapshot.next());
                snap.put("checkpointId", snapshot.config().checkPointId().orElse(""));
                OverAllState os = snapshot.state();
                if (os != null) {
                    // 只序列化 data()，不要整个 OverAllState（含 Store 引用）
                    Map<String, Object> data;
                    try {
                        data = os.data();
                        if (data == null) data = Collections.emptyMap();
                    } catch (Exception e) {
                        data = Collections.singletonMap("__serializeError", e.toString());
                    }
                    snap.put("state", data);
                    if (candidateName.isEmpty()) {
                        candidateName = os.value("candidateName")
                                .or(() -> os.value("candidate_name"))
                                .map(Object::toString).orElse("");
                    }
                    if (targetPosition.isEmpty()) {
                        targetPosition = os.value("targetPosition")
                                .or(() -> os.value("target_position"))
                                .map(Object::toString).orElse("");
                    }
                } else {
                    snap.put("state", Collections.emptyMap());
                }
                latestNode = snapshot.node();
                latestNext = snapshot.next();
                snapshots.add(snap);
                if (idx >= 200) break; // 防止极端情况内存溢出
            } catch (Exception snapEx) {
                String hint = "unknown";
                try { hint = String.valueOf(snapshot.node()) + "/" + snapshot.next(); } catch (Exception ignore) {}
                log.warn("[HR招聘][checkpoint/history] 单快照处理跳过，idx={} nodeHint={} err={}",
                        idx, hint, snapEx.toString());
            }
        }
        // 展示排序：① 先按【节点阶段枚举序】从早到晚（前端按 node 分组手风琴时，每组展示顺序和流程向导一致）
        //           ② 同 node 内部按循环 idx 降序（新版本在上，用户在每节点手风琴里最容易点到最新版时间旅行）
        final Map<String, Integer> nodeOrderCache = new HashMap<>();
        for (RecruitmentNode rn : RecruitmentNode.values()) {
            nodeOrderCache.put(rn.getNode(), rn.ordinal());
        }
        int scorerOrdinal = Math.min(
                Math.min(nodeOrderCache.getOrDefault("java_scorer_node", 5),
                        nodeOrderCache.getOrDefault("frontend_scorer_node", 5)),
                nodeOrderCache.getOrDefault("algorithm_scorer_node", 5));
        int maxOrder = RecruitmentNode.values().length;
        snapshots.sort((a, b) -> {
            String na = String.valueOf(a.getOrDefault("node", ""));
            String nb = String.valueOf(b.getOrDefault("node", ""));
            int oa = phaseOrderOf(na, nodeOrderCache, scorerOrdinal, maxOrder);
            int ob = phaseOrderOf(nb, nodeOrderCache, scorerOrdinal, maxOrder);
            if (oa != ob) return Integer.compare(oa, ob);
            // 同节点：idx 降序 = 新版置顶
            long ia = ((Number) a.getOrDefault("index", 0L)).longValue();
            long ib = ((Number) b.getOrDefault("index", 0L)).longValue();
            return Long.compare(ib, ia);
        });

        // 最新节点 / 下一节点：取【阶段序最大】快照对应的 node/next（若同阶段多版本，取 idx 最大 = 最新）。
        //     不再使用"列表首快照"（首快照现在是最早期 START，因为我们按流程阶段序升序）。
        if (!snapshots.isEmpty()) {
            Map<String, Object> latest = snapshots.get(snapshots.size() - 1);
            int bestOrder = -1;
            long bestIdx = -1;
            for (Map<String, Object> s : snapshots) {
                int o = phaseOrderOf(String.valueOf(s.getOrDefault("node","")),
                        nodeOrderCache, scorerOrdinal, maxOrder);
                long i = ((Number) s.getOrDefault("index",0L)).longValue();
                if (o > bestOrder || (o == bestOrder && i > bestIdx)) {
                    bestOrder = o; bestIdx = i; latest = s;
                }
            }
            latestNode = String.valueOf(latest.getOrDefault("node", latestNode));
            latestNext = String.valueOf(latest.getOrDefault("next", latestNext));
        }

        log.info("[HR招聘][checkpoint/history][DEBUG-2] normalized={}, history={}, snapshots.size={}, cn={}, tp={}, lastNode={}, lastNext={}",
                normalized, history.size(), snapshots.size(), candidateName, targetPosition, latestNode, latestNext);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("threadId", normalized);
        resp.put("snapshotCount", snapshots.size());
        resp.put("candidateName", candidateName);
        resp.put("targetPosition", targetPosition);
        resp.put("latestNode", latestNode);
        resp.put("latestNext", latestNext);
        resp.put("snapshots", snapshots);
        return BaseResponse.success(ErrorTypeEnum.SUCCESS, resp);
    }

    /**
     * 时间旅行 — 从指定 Checkpoint 重放执行
     *
     * <p>实现方式（框架原生支持）：
     * 1. 通过 getStateHistory 找到对应 checkpointId 的 StateSnapshot
     * 2. 使用 {@code RunnableConfig.builder(snapshot.config()).threadId(replayThreadId)} fork 出全新线程，
     *    保留原 checkPointId（触发"从该快照恢复"的语义），更换 threadId（避免污染原线程历史）
     * 3. compiledGraph.stream(emptyMap, forkedConfig) 从该 checkpoint 直接恢复，不重跑前置 AI 节点
     * 4. 到达后续 HITL 即中断，用新 replayThreadId 保存 Redis 会话并返回给前端
     */
    @PostMapping("/checkpoint/replay")
    @Operation(summary = "从checkpoint重放", description = "时间旅行：按checkpointId恢复状态，不重跑前置节点，0秒跳到目标历史点继续")
    public BaseResponse<Map<String, Object>> replayFromCheckpoint(@RequestBody @Valid ReplayRequest req) {
        String originalThreadId = normalizeThreadId(req.getThreadId());
        String targetCpId = req.getCheckPointId();
        log.info("[HR招聘][checkpoint/replay] 开始时间旅行 originalThreadId={} targetCpId={}", originalThreadId, targetCpId);

        // 1) 获取原始线程的历史快照
        RunnableConfig historyConfig = RunnableConfig.builder().threadId(originalThreadId).build();
        Collection<StateSnapshot> history;
        try {
            history = compiledGraph.getStateHistory(historyConfig);
        } catch (Exception e) {
            log.error("[HR招聘][checkpoint/replay] 取历史失败 originalThreadId={}", originalThreadId, e);
            throw new BusinessException(ErrorTypeEnum.SYSTEM_ERROR, "获取状态历史异常: " + e.getMessage());
        }

        // 2) 在历史快照中找到 checkPointId 匹配的检查点
        StateSnapshot targetSnapshot = null;
        for (StateSnapshot snapshot : history) {
            String cpId = snapshot.config().checkPointId().orElse("");
            if (cpId.equals(targetCpId)) {
                targetSnapshot = snapshot;
                log.info("[HR招聘][checkpoint/replay] 找到匹配快照 idx cpId={} node={} next={}",
                        cpId, snapshot.node(), snapshot.next());
                break;
            }
        }
        if (targetSnapshot == null) {
            throw new BusinessException(ErrorTypeEnum.NOT_FOUND_ERROR,
                    "未找到 checkpointId=" + targetCpId + "，请确认 threadId/checkpointId 正确");
        }

        // 2.5) 若来源快照已到流程末端（下一节点=END/__END__ 或空），提前返回友好错误
        String nextNode = targetSnapshot.next();
        if (nextNode == null || nextNode.isBlank()
                || "END".equalsIgnoreCase(nextNode.replace("_", ""))) {
            throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR,
                    "选择的快照已是流程最终状态，无后续节点可继续。请选择更早的快照版本。");
        }

        // 3) 先在 Redis 中为全新 replayThreadId 克隆原线程的 checkpoint 存储，
        //    使 RedisSaver.get/list 能识别 replayThreadId（否则 getActiveThreadId 返回 null→"Resume request without a valid checkpoint!"）。
        //    新 replay 线程会在全新的 internal threadId bucket 中读写 checkpoint，100% 不污染原线程。
        String replayThreadId = "RECRUITMENT-" + UUID.randomUUID()
                + "-replay-" + System.currentTimeMillis();
        prepareReplayThreadRedis(originalThreadId, replayThreadId);

        log.info("[HR招聘][checkpoint/replay] 原快照 config.checkPointId={} 原快照 config.threadId={}",
                targetSnapshot.config().checkPointId().orElse("<EMPTY>"),
                targetSnapshot.config().threadId().orElse("<EMPTY>"));

        RunnableConfig forkedConfig = RunnableConfig.builder(targetSnapshot.config())
                .threadId(replayThreadId)
                .checkPointId(targetCpId)    // 显式设定，防止 Builder 复制构造时没带上 checkPointId
                .build();

        log.info("[HR招聘][checkpoint/replay] 新fork config: checkPointId={}, threadId={}",
                forkedConfig.checkPointId().orElse("<EMPTY>"),
                forkedConfig.threadId().orElse("<EMPTY>"));
        log.info("[HR招聘][checkpoint/replay] fork新线程 original={} → replay={}，从快照节点={} 下一节点={}",
                originalThreadId, replayThreadId, targetSnapshot.node(), targetSnapshot.next());

        // 4) 从 checkpoint 恢复执行，不重跑前置 AI 节点（状态已在快照里）
        List<NodeOutput> outputs = new ArrayList<>();
        try {
            // 不要传 null，传空 Map，避免内部空指针
            compiledGraph.stream(new HashMap<>(), forkedConfig)
                    .toIterable()
                    .forEach(outputs::add);
        } catch (Exception e) {
            log.error("[HR招聘][checkpoint/replay] 重放失败 replayThreadId={}", replayThreadId, e);
            throw new BusinessException(ErrorTypeEnum.SYSTEM_ERROR, "时间旅行重放失败: " + e.getMessage());
        }

        // 5) 用 buildResult 统一处理中断/完成，但注意 buildResult 内部使用 config.threadId()
        //    这里 forkedConfig.threadId = replayThreadId，所以 Redis 中断会话和返回都是 replayThreadId，不会覆盖原线程
        BaseResponse<Map<String, Object>> baseResponse = buildResult(outputs, forkedConfig, targetSnapshot.node());
        // 补充时间旅行的元信息（字段对齐 HrRecruitmentDemoController#replayFromCheckpoint 响应）
        if (baseResponse != null && baseResponse.getData() != null) {
            Map<String, Object> data = baseResponse.getData();
            data.put("originalThreadId", originalThreadId);
            data.put("forkedFromCheckpoint", targetCpId);
            data.put("forkedFromNode", targetSnapshot.node());
            data.put("replayMode", true);
            // 重放实际经过的节点列表（纯内存跳过，无LLM调用）
            List<String> completedNodes = new ArrayList<>();
            for (NodeOutput output : outputs) {
                if (!(output instanceof InterruptionMetadata) && !output.isEND()) {
                    completedNodes.add(output.node());
                }
            }
            data.put("completedNodes", completedNodes);
            data.put("replayExecutedNodes", completedNodes.size());
            data.put("lastNode", outputs.isEmpty() ? "END"
                    : (outputs.get(outputs.size() - 1).isEND() ? "END" : outputs.get(outputs.size() - 1).node()));
        }
        return baseResponse;
    }

    // ---------- Time Travel: Redis thread fork helper ----------
    /**
     * 根据节点名称映射到【流程阶段序】。越小越早期，越大越后期。
     * 用于：/checkpoint/history 列表按阶段稳定排序。
     */
    private static int phaseOrderOf(String nodeName, Map<String,Integer> enumOrder, int scorerOrder, int maxOrder) {
        if (nodeName == null) return maxOrder + 1;
        if (nodeName.startsWith("__START__") || "start".equals(nodeName)) return -1;
        if (nodeName.startsWith("__PARALLEL__")) {
            // parallel 包裹 scorer：与 scorer 同阶段
            return scorerOrder;
        }
        if ("END".equalsIgnoreCase(nodeName)) return maxOrder + 100;
        // 拒信 reject / 结束分支：放最后（END 前）
        if (nodeName.contains("reject") || nodeName.contains("rejection")) return maxOrder + 50;
        // 已知枚举外的路由节点（框架工作流定义但未录入 RecruitmentNode 枚举）
        switch (nodeName) {
            case "scorer_router_node":     return scorerOrder - 1;    // 三选一 scorer 之前
            case "screen_resume_node":     return enumOrder.getOrDefault("screen_resume_node", 1);
            default: break;
        }
        Integer order = enumOrder.get(nodeName);
        return order != null ? order : maxOrder + 2;
    }
    /** RedisSaver 常量（与 RedisSaver.THREAD_META_PREFIX / CHECKPOINT_PREFIX / FIELD_* 保持一致，已通过反编译 class 验证） */
    private static final String THREAD_META_PREFIX = "graph:thread:meta:";
    private static final String CHECKPOINT_PREFIX  = "graph:checkpoint:content:";
    private static final String F_THREAD_ID        = "thread_id";
    private static final String F_THREAD_NAME      = "thread_name";
    private static final String F_IS_RELEASED      = "is_released";
    private static final String S_FALSE            = "false";

    /**
     * 在 Redis 中为 replayThreadId 克隆原线程的 checkpoint 数据空间。
     * <ul>
     *   <li>原线程 meta → 取出 internal threadId (实际 bucket key 后缀)</li>
     *   <li>生成全新 internal UUID actualId 供 replay 线程使用</li>
     *   <li>复制原 bucket 全部序列化 checkpoint (LinkedList bytes) 到新 bucket（fork 后互不影响）</li>
     *   <li>写入 replayThreadName → newActualId meta 及 newActualId → replayThreadName alias meta，使 RedisSaver get/list/put 全部走新空间</li>
     * </ul>
     * 100% 不修改原线程的任何 Redis 数据（只读原 bucket，不写原 key）。
     */
    private void prepareReplayThreadRedis(String originalThreadName, String replayThreadName) {
        if (redissonClient == null) {
            throw new BusinessException(ErrorTypeEnum.SYSTEM_ERROR,
                    "当前系统降级为 MemorySaver，无法执行时间旅行。请检查 Redis 连接后再试。");
        }
        try {
            // A. 读原线程 meta，确认未 release 并拿到实际 bucket 后缀 internal threadId
            RMap<Object, Object> origMeta = redissonClient.getMap(THREAD_META_PREFIX + originalThreadName);
            String origActualId = (String) origMeta.get(F_THREAD_ID);
            String origReleased = (String) origMeta.getOrDefault(F_IS_RELEASED, S_FALSE);
            if (origActualId == null || origActualId.isBlank()) {
                throw new BusinessException(ErrorTypeEnum.NOT_FOUND_ERROR,
                        "原线程 threadId=" + originalThreadName + " 在 Redis 中未注册为活跃会话，无法时间旅行");
            }
            if ("true".equalsIgnoreCase(origReleased)) {
                throw new BusinessException(ErrorTypeEnum.PARAMS_ERROR,
                        "原线程已释放（is_released=true），无法时间旅行");
            }

            // B. 复制 checkpoint 内容 bucket
            String origBucketKey = CHECKPOINT_PREFIX + origActualId;
            RBucket<String> origBucket = redissonClient.getBucket(origBucketKey);
            String serialized = origBucket.get();
            if (serialized == null || serialized.isBlank()) {
                throw new BusinessException(ErrorTypeEnum.NOT_FOUND_ERROR,
                        "原线程 checkpoint 数据为空（Redis bucket=" + origBucketKey + "），无法时间旅行");
            }
            String newActualId = UUID.randomUUID().toString();
            String newBucketKey = CHECKPOINT_PREFIX + newActualId;
            redissonClient.getBucket(newBucketKey).set(serialized);

            // C. meta: replayName → newActualId (RedisSaver.getActiveThreadId(replayName) 将命中 newActualId)
            RMap<Object, Object> replayNameMeta = redissonClient.getMap(THREAD_META_PREFIX + replayThreadName);
            replayNameMeta.put(F_THREAD_ID, newActualId);
            replayNameMeta.put(F_THREAD_NAME, replayThreadName);
            replayNameMeta.put(F_IS_RELEASED, S_FALSE);

            // D. meta: newActualId (internal id alias) → thread_name=replayName （RedisSaver.put 的 getOrCreateThreadId 后续会用到）
            RMap<Object, Object> newActualMeta = redissonClient.getMap(THREAD_META_PREFIX + newActualId);
            newActualMeta.put(F_THREAD_NAME, replayThreadName);
            newActualMeta.put(F_IS_RELEASED, S_FALSE);

            log.info("[HR招聘][checkpoint/replay] Redis 克隆完成: origName={} origActual={} -> replayName={} newActual={} cpBytes={}",
                    originalThreadName, origActualId, replayThreadName, newActualId, serialized.length());
        } catch (BusinessException be) {
            throw be;
        } catch (Exception e) {
            log.error("[HR招聘][checkpoint/replay] Redis 克隆失败 orig={} replay={}", originalThreadName, replayThreadName, e);
            throw new BusinessException(ErrorTypeEnum.SYSTEM_ERROR, "时间旅行前置失败: " + e.getMessage());
        }
    }

    private BaseResponse<Map<String, Object>> buildResult(List<NodeOutput> outputs, RunnableConfig config, String stage) {
        String threadId = config.threadId().get();
        Map<String, Object> resultMap = new LinkedHashMap<>();
        resultMap.put("threadId", threadId);

        InterruptionMetadata metadata = outputs.stream()
                .filter(data -> data instanceof InterruptionMetadata)
                .map(data -> (InterruptionMetadata) data)
                .findFirst().orElse(null);

        if (metadata != null) {
            InterruptionSession session = redisService.saveInterruption(threadId, metadata);
            resultMap.put("status", "interrupted");
            resultMap.put("node", session.getNode());
            resultMap.put("message", session.getMessage() != null ? session.getMessage() : "");
            fillInterruptedData(session, resultMap);
            log.info("[HR招聘全流程] 中断信息 threadId={}, 中断节点={}", threadId, session.getNode());
            return BaseResponse.success(ErrorTypeEnum.SUCCESS, resultMap);
        }

        boolean reachedEnd = outputs.stream().anyMatch(NodeOutput::isEND);
        if (reachedEnd) {
            redisService.clearInterruption(threadId);
            resultMap.put("status", "done");
            OverAllState finalState = outputs.stream()
                    .filter(state -> !state.isEND())
                    .reduce((a, b) -> b)
                    .map(NodeOutput::state)
                    .orElse(null);
            if (finalState != null) {
                resultMap.put("final_decision", finalState.value("final_decision").map(Object::toString).orElse(""));
                resultMap.put("content", finalState.value("offerMsg")
                        .map(Object::toString)
                        .orElse(finalState.value("rejectMsg").map(Object::toString).orElse("")));
            }
            log.info("[HR招聘全流程] 执行完成 threadId={}", threadId);
            return BaseResponse.success(ErrorTypeEnum.SUCCESS, resultMap);
        }

        resultMap.put("status", "running");
        log.warn("[招聘流程] 未中断也未结束 threadId={}", threadId);
        return BaseResponse.success(ErrorTypeEnum.SUCCESS, resultMap);
    }

    private void fillInterruptedData(InterruptionSession meta, Map<String, Object> data) {
        String node = meta.getNode();
        if (node.equals(SCORE_APPROVAL.getNode())) {
            data.put("score_summary", String.valueOf(meta.get("score_summary")));
            data.put("score_grade", String.valueOf(meta.get("score_grade")));
            data.put("next_action", "approveScore 或 reject");
        } else if (node.equals(CANDIDATE_SUBMIT.getNode())) {
            data.put("interview_questions", String.valueOf(meta.get("interview_questions")));
            data.put("next_action", "submitAnswer");
        } else if (node.equals(FIRST_INTERVIEW.getNode())) {
            data.put("first_prefill", String.valueOf(meta.get("first_prefill")));
            data.put("next_action", "firstInterview 或 reject");
        } else if (node.equals(SECOND_INTERVIEW.getNode())) {
            data.put("second_prefill", String.valueOf(meta.get("second_prefill")));
            data.put("next_action", "secondInterview 或 reject");
        } else if (node.equals(HR_INTERVIEW.getNode())) {
            data.put("hr_prefill", String.valueOf(meta.get("hr_prefill")));
            data.put("next_action", "hrInterview 或 reject");
        } else if (node.equals(BACKGROUND_DECISION.getNode())) {
            data.put("bg_prefill", String.valueOf(meta.get("bg_prefill")));
            data.put("next_action", "backgroundDecision 或 reject");
        } else if (node.equals(OFFER_APPROVAL.getNode())) {
            data.put("offer_content", String.valueOf(meta.get("offer_content")));
            data.put("next_action", "approveOffer 或 reject");
        } else {
            data.put("next_action", "未知");
        }
    }

    private static final List<String> NODE_ORDER = Arrays.asList(
            SCORE_APPROVAL.getNode(),
            CANDIDATE_SUBMIT.getNode(),
            FIRST_INTERVIEW.getNode(),
            SECOND_INTERVIEW.getNode(),
            HR_INTERVIEW.getNode(),
            BACKGROUND_DECISION.getNode(),
            OFFER_APPROVAL.getNode()
    );

    /**
     * 校验 提交节点 是否匹配 当前中断节点
     * @param threadId
     * @param submitNode
     */
    private void assertStageMatch(String threadId, String submitNode) {
        InterruptionSession meta = redisService.getInterruption(threadId);
        if (meta == null) {
            throw new BusinessException(ErrorTypeEnum.NOT_FOUND_ERROR,
                    "未找到活跃的中断会话: " + threadId);
        }
        int submitIdx = NODE_ORDER.indexOf(submitNode);
        int actualIdx = NODE_ORDER.indexOf(meta.getNode());
        if (submitIdx < 0 || actualIdx < 0) {
            log.warn("[招聘流程] 节点不在NODELIST中 submitNode={} actualNode={}", submitNode, meta.getNode());
            return;
        }
        // 允许提交的节点 == 中断节点（正常单步）
        // 允许提交的节点在中断节点之前（前一次stream已经连续推进到后续HITL节点，AI预填跑了多个）
        if (submitIdx > actualIdx) {
            throw new BusinessException(ErrorTypeEnum.OPERATION_ERROR,
                    "当前中断节点为 " + meta.getNode() + "，与预期 " + submitNode + " 不符" +
                    "（流程已自动推进，可刷新页面查看最新状态）");
        }
        if (submitIdx < actualIdx) {
            log.info("[招聘流程] 提交节点 {} 早于当前中断节点 {}，视为重复提交，放行", submitNode, meta.getNode());
        }
    }

    // ==================== 辅助方法 ====================

    /**
     * 归一化 threadId：兼容用户直接粘贴 Redis key（如 agent:approve_interrupted:RECRUITMENT-xxx），
     * 自动剥离前缀，只保留 RECRUITMENT- 开头的线程ID
     */
    private String normalizeThreadId(String raw) {
        if (raw == null) {
            return null;
        }
        String s = raw.trim();
        int idx = s.indexOf("RECRUITMENT-");
        return idx > 0 ? s.substring(idx) : s;
    }
}
