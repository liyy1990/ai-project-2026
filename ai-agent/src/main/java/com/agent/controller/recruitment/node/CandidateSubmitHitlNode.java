package com.agent.controller.recruitment.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.action.AsyncNodeActionWithConfig;
import com.alibaba.cloud.ai.graph.action.InterruptableAction;
import com.alibaba.cloud.ai.graph.action.InterruptionMetadata;
import lombok.extern.slf4j.Slf4j;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * @Author LiYuanYuan
 * @Description: 提交笔试题答案节点
 * @Version 1.0
 */
@Slf4j
public class CandidateSubmitHitlNode implements AsyncNodeActionWithConfig, InterruptableAction {

        @Override
        public CompletableFuture<Map<String, Object>> apply(OverAllState state, RunnableConfig config) {
            String status = state.value("candidate_status").map(Object::toString).orElse("waiting");
            log.info("[HITL: 提交笔试题答案节点] 执行中... candidate_status={}", status);
            return CompletableFuture.completedFuture(Map.of("status", "checking_answer"));
        }

        @Override
        public Optional<InterruptionMetadata> interrupt(String nodeId, OverAllState state, RunnableConfig config) {
            String candidateStatus = state.value("candidate_status").map(Object::toString).orElse("");

            if ("submitted".equals(candidateStatus)) {
                log.info("[HITL: 提交笔试题答案节点] 候选人已提交笔试题答案，放行");
                return Optional.empty();
            }

            log.info("[HITL: 提交笔试题答案节点] 等待候选人提交笔试题答案...");
            String interviewQuestions = state.value("interview_questions").map(Object::toString).orElse("暂无笔试题");
            InterruptionMetadata metadata = InterruptionMetadata.builder(nodeId, state)
                    .addMetadata("message", "等待候选人提交笔试题答案...")
                    .addMetadata("node", nodeId)
                    .addMetadata("action", "POST /api/recruitment/submit-answer/{threadId}")
                    .addMetadata("interview_questions", interviewQuestions)
                    .build();

            return Optional.of(metadata);
        }
    }