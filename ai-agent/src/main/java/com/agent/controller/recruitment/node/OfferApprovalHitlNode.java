package com.agent.controller.recruitment.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.action.AsyncNodeActionWithConfig;
import com.alibaba.cloud.ai.graph.action.InterruptableAction;
import com.alibaba.cloud.ai.graph.action.InterruptionMetadata;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Slf4j
public class OfferApprovalHitlNode implements AsyncNodeActionWithConfig, InterruptableAction {

    @Override
    public CompletableFuture<Map<String, Object>> apply(OverAllState state, RunnableConfig config) {
        Optional<Object> existingApproved = state.value("offer_approved");

        if (existingApproved.isPresent()) {
            boolean approved = existingApproved
                    .map(v -> Boolean.parseBoolean(v.toString())).orElse(false);
            String originalOffer = state.value("offer_content").map(Object::toString).orElse("");
            String modifiedOffer = state.value("offer_content_modified").map(Object::toString).orElse("");
            String finalOfferContent = modifiedOffer.isEmpty() ? originalOffer : modifiedOffer;
            String comment = state.value("offer_comment").map(Object::toString).orElse("");

            log.info("[HITL: Offer审批节点] 人工审批完成, approved={}", approved);

            Map<String, Object> result = new HashMap<>();
            result.put("offer_content", finalOfferContent);
            result.put("offer_comment", comment);
            result.put("offer_approved", approved);
            return CompletableFuture.completedFuture(result);
        }

        boolean approved = state.value("offer_approved")
                .map(v -> Boolean.parseBoolean(v.toString())).orElse(false);
        log.info("[HITL: Offer审批节点] 执行中... offer_approved={}", approved);
        return CompletableFuture.completedFuture(Map.of("status", "checking_approval"));
    }

    @Override
    public Optional<InterruptionMetadata> interrupt(String nodeId, OverAllState state, RunnableConfig config) {
        boolean approved = state.value("offer_approved")
                .map(v -> Boolean.parseBoolean(v.toString())).orElse(false);

        if (approved) {
            log.info("[HITL: Offer审批节点] Offer 已批准，放行");
            return Optional.empty();
        }

        log.info("[HITL: Offer审批节点] 等待 HR 审批 Offer...");
        String offerContent = state.value("offer_content").map(Object::toString).orElse("暂无 Offer 内容");
        InterruptionMetadata metadata = InterruptionMetadata.builder(nodeId, state)
                .addMetadata("message", "等待 HR 审批 Offer...")
                .addMetadata("node", nodeId)
                .addMetadata("action", "POST /api/recruitment/approve/{threadId} 或 POST /api/recruitment/reject/{threadId}")
                .addMetadata("offer_content", offerContent)
                .build();

        return Optional.of(metadata);
    }
}
