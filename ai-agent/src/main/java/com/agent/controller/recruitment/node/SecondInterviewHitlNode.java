package com.agent.controller.recruitment.node;

import com.agent.common.enums.ResumeStatusEnum;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.action.AsyncNodeActionWithConfig;
import com.alibaba.cloud.ai.graph.action.InterruptableAction;
import com.alibaba.cloud.ai.graph.action.InterruptionMetadata;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

@Slf4j
public class SecondInterviewHitlNode implements AsyncNodeActionWithConfig, InterruptableAction {

    private final DashScopeChatModel chatModel;

    public SecondInterviewHitlNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public CompletableFuture<Map<String, Object>> apply(OverAllState state, RunnableConfig config) {
        Optional<Object> existingDecision = state.value("second_decision");

        if (existingDecision.isPresent()) {
            String prefill = state.value("second_prefill").map(Object::toString).orElse("");
            String finalResult = state.value("second_result").map(Object::toString).orElse(prefill);
            String comment = state.value("second_comment").map(Object::toString).orElse("");
            String decision = state.value("second_decision").map(Object::toString).orElse("pass");

            log.info("[HITL: 二面节点] 人工确认完成, decision={}", decision);

            Map<String, Object> result = new HashMap<>();
            result.put("second_result", finalResult);
            result.put("second_comment", comment);
            result.put("second_decision", decision);
            result.put("status", ResumeStatusEnum.SECOND_INTERVIEWED.getCode());
            return CompletableFuture.completedFuture(result);
        }

        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String firstResult = state.value("first_result").map(Object::toString).orElse("");
        String answerScore = state.value("answer_score").map(Object::toString).orElse("");
        String targetPosition = state.value("targetPosition").map(Object::toString).orElse("通用岗位");

        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String secondPrefill = chatClient.prompt()
                .system("""
                        你是公司的 VP/部门负责人，负责第二轮技术面试（终面）。

                        终面原则：
                        1. 不仅看技术能力，更看潜力和价值观匹配
                        2. 考虑候选人是否能带来团队增值
                        3. 关注候选人的长期发展潜力

                        请严格按照以下 JSON 格式输出，不要包含其他文本：
                        {
                            "total_score": 综合评分（0-10的整数）,
                            "decision": "STRONG_HIRE 或 HIRE 或 NO_HIRE",
                            "strengths": "候选人核心优势（1-2句话）",
                            "concerns": "潜在风险或不足（1-2句话）",
                            "summary": "终面评估总结（2-3句话）"
                        }
                        """)
                .user("""
                        你正在进行【%s】岗位的第二轮技术面试（终面）。

                        候选人信息：%s

                        笔试成绩：%s

                        一面技术面试结果：%s

                        请基于以上信息做出最终录用决策。
                        """.formatted(targetPosition, resumeInfo, answerScore,
                        firstResult.isEmpty() ? "暂无数据" : firstResult))
                .call()
                .content();

        log.info("[HITL: 二面节点] AI预填完成, 等待人工确认");

        Map<String, Object> result = new HashMap<>();
        result.put("second_prefill", secondPrefill);
        result.put("second_result", secondPrefill);
        result.put("second_decision", "");
        result.put("second_comment", "");
        result.put("status", ResumeStatusEnum.SECOND_INTERVIEWED.getCode());
        return CompletableFuture.completedFuture(result);
    }

    @Override
    public Optional<InterruptionMetadata> interrupt(String nodeId, OverAllState state, RunnableConfig config) {
        boolean hasDecision = state.value("second_decision")
                .map(v -> !v.toString().isEmpty())
                .orElse(false);

        if (hasDecision) {
            log.info("[HITL: 二面节点] 已收到人工决策: {}, 放行",
                    state.value("second_decision").orElse("unknown"));
            return Optional.empty();
        }

        String secondPrefill = state.value("second_prefill").map(Object::toString).orElse("");
        String secondResult = state.value("second_result").map(Object::toString).orElse("");

        log.info("[HITL: 二面节点] 等待面试官确认二面结果...");

        return Optional.of(InterruptionMetadata.builder(nodeId, state)
                .addMetadata("message", "等待面试官确认二面结果...")
                .addMetadata("node", nodeId)
                .addMetadata("second_prefill", secondPrefill)
                .addMetadata("second_result", secondResult)
                .build());
    }
}
