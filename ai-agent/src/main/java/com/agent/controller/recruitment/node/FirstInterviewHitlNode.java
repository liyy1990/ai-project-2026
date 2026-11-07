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
public class FirstInterviewHitlNode implements AsyncNodeActionWithConfig, InterruptableAction {

    private final DashScopeChatModel chatModel;

    public FirstInterviewHitlNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public CompletableFuture<Map<String, Object>> apply(OverAllState state, RunnableConfig config) {
        Optional<Object> existingDecision = state.value("first_decision");

        if (existingDecision.isPresent()) {
            String prefill = state.value("first_prefill").map(Object::toString).orElse("");
            String finalResult = state.value("first_result").map(Object::toString).orElse(prefill);
            String comment = state.value("first_comment").map(Object::toString).orElse("");
            String decision = state.value("first_decision").map(Object::toString).orElse("pass");

            log.info("[HITL: 一面节点] 人工确认完成, decision={}", decision);

            Map<String, Object> result = new HashMap<>();
            result.put("first_result", finalResult);
            result.put("first_comment", comment);
            result.put("first_decision", decision);
            result.put("status", ResumeStatusEnum.FIRST_INTERVIEWED.getCode());
            return CompletableFuture.completedFuture(result);
        }

        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String targetPosition = state.value("targetPosition").map(Object::toString).orElse("通用岗位");
        String answerScore = state.value("answer_score").map(Object::toString).orElse("");

        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String firstPrefill = chatClient.prompt()
                .system("""
                        你是一位资深技术面试官（P7 级别），负责第一轮技术面试。

                        面试维度（每项 0-10 分）：
                        1. 核心技术栈掌握程度
                        2. 系统设计能力
                        3. 问题解决能力
                        4. 技术视野与学习能力

                        面试风格：由浅入深，注重实战场景。

                        请严格按照以下 JSON 格式输出，不要包含其他文本：
                        {
                            "total_score": 综合评分（0-10的整数）,
                            "dimensions": {
                                "tech_stack": 核心技术栈得分,
                                "system_design": 系统设计得分,
                                "problem_solving": 问题解决得分,
                                "tech_vision": 技术视野得分
                            },
                            "recommendation": "PASS 或 FAIL",
                            "summary": "面试评估总结（2-3句话）"
                        }
                        """)
                .user("""
                        你正在进行【%s】岗位的第一轮技术面试。

                        候选人信息：%s

                        笔试成绩：%s

                        请基于候选人简历和笔试成绩进行技术面试评估。
                        综合分 >= 8 建议通过（PASS），否则建议不通过（FAIL）。
                        """.formatted(targetPosition, resumeInfo, answerScore))
                .call()
                .content();

        log.info("[HITL: 一面节点] AI预填完成, 等待人工确认");

        Map<String, Object> result = new HashMap<>();
        result.put("first_prefill", firstPrefill);
        result.put("first_result", firstPrefill);
        result.put("first_decision", "");
        result.put("first_comment", "");
        result.put("status", ResumeStatusEnum.FIRST_INTERVIEWED.getCode());
        return CompletableFuture.completedFuture(result);
    }

    @Override
    public Optional<InterruptionMetadata> interrupt(String nodeId, OverAllState state, RunnableConfig config) {
        boolean hasDecision = state.value("first_decision")
                .map(v -> !v.toString().isEmpty())
                .orElse(false);

        if (hasDecision) {
            log.info("[HITL: 一面节点] 已收到人工决策: {}, 放行",
                    state.value("first_decision").orElse("unknown"));
            return Optional.empty();
        }

        String firstPrefill = state.value("first_prefill").map(Object::toString).orElse("");
        String firstResult = state.value("first_result").map(Object::toString).orElse("");

        log.info("[HITL: 一面节点] 等待面试官确认一面结果...");

        return Optional.of(InterruptionMetadata.builder(nodeId, state)
                .addMetadata("message", "等待面试官确认一面结果...")
                .addMetadata("node", nodeId)
                .addMetadata("first_prefill", firstPrefill)
                .addMetadata("first_result", firstResult)
                .build());
    }
}
