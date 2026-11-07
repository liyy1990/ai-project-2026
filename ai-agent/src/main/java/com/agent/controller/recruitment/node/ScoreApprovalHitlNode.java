package com.agent.controller.recruitment.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.action.AsyncNodeActionWithConfig;
import com.alibaba.cloud.ai.graph.action.InterruptableAction;
import com.alibaba.cloud.ai.graph.action.InterruptionMetadata;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import static com.agent.common.enums.ApproveEnum.*;

/**
 * @Author LiYuanYuan
 * @Description: HITL: 评分汇总确认节点
 * @Version 1.0
 */
@Slf4j
public class ScoreApprovalHitlNode implements AsyncNodeActionWithConfig, InterruptableAction {

    @Override
    public CompletableFuture<Map<String, Object>> apply(OverAllState state, RunnableConfig config) {
        Optional<Object> result = state.value("approve_result");

        if (result.isPresent()) {
            String approveResult = state.value("approve_result").map(Object::toString).orElse(REJECT.getCode());
            String approvalOpinion = state.value("approval_opinion").map(Object::toString).orElse("");

            log.info("[HITL: 评分汇总确认节点] 人工决策完成, approveResult={}, approvalOpinion={}", approveResult, approvalOpinion);

            Map<String, Object> resultMap = new HashMap<>();
            resultMap.put("approve_result", approveResult);
            resultMap.put("approval_opinion", approvalOpinion);
            return CompletableFuture.completedFuture(resultMap);
        }

        log.info("[HITL: 评分汇总确认节点] 等待HR确认评分结果...");
        return CompletableFuture.completedFuture(Map.of("hitl_status", "pending_review"));
    }

    @Override
    public Optional<InterruptionMetadata> interrupt(String nodeId, OverAllState state, RunnableConfig config) {
        Optional<Object> approveResult = state.value("approve_result");

        if (approveResult.isPresent()) {
            log.info("[HITL: 评分汇总确认节点] 已收到人工决策: {}", approveResult.get());
            return Optional.empty();
        }

        String scoreSummary = state.value("score_summary").map(Object::toString).orElse("暂无");
        String scoreGrade = state.value("score_grade").map(Object::toString).orElse("未知");

        log.info("[HITL: 评分汇总确认节点] 等待HR确认 | 评分汇总:{} | 等级:{} | threadId:{}",
                scoreSummary, scoreGrade, config.threadId());

        return Optional.of(InterruptionMetadata.builder(nodeId, state)
                .addMetadata("message", "等待 HR 确认评分结果...")
                .addMetadata("score_summary", scoreSummary)
                .addMetadata("score_grade", scoreGrade)
                .addMetadata("approve_result",
                        List.of(PASS.getCode(),
                                SKIP.getCode(),
                                REJECT.getCode()))
                .build());
    }
}
