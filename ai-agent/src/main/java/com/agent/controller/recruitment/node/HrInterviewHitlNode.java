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
public class HrInterviewHitlNode implements AsyncNodeActionWithConfig, InterruptableAction {

    private final DashScopeChatModel chatModel;

    public HrInterviewHitlNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public CompletableFuture<Map<String, Object>> apply(OverAllState state, RunnableConfig config) {
        Optional<Object> existingDecision = state.value("hr_decision");

        if (existingDecision.isPresent()) {
            String prefill = state.value("hr_prefill").map(Object::toString).orElse("");
            String finalResult = state.value("hr_result").map(Object::toString).orElse(prefill);
            String comment = state.value("hr_comment").map(Object::toString).orElse("");
            String decision = state.value("hr_decision").map(Object::toString).orElse("pass");

            log.info("[HITL: HR面试节点] 人工确认完成, decision={}", decision);

            Map<String, Object> result = new HashMap<>();
            result.put("hr_result", finalResult);
            result.put("hr_comment", comment);
            result.put("hr_decision", decision);
            result.put("final_result", finalResult);
            result.put("status", ResumeStatusEnum.HR_INTERVIEWED.getCode());
            return CompletableFuture.completedFuture(result);
        }

        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String answerScore = state.value("answer_score").map(Object::toString).orElse("");
        String firstResult = state.value("first_result").map(Object::toString).orElse("");
        String secondResult = state.value("second_result").map(Object::toString).orElse("");

        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String hrPrefill = chatClient.prompt()
                .system("""
                        你是一位经验丰富的 HR 面试官，负责第三轮 HR 面试（终面）。

                        面试维度（每项 0-10 分）：
                        1. 沟通表达能力
                        2. 逻辑思维能力
                        3. 文化契合度
                        4. 综合推荐度

                        请严格按照以下 JSON 格式输出，不要包含其他文本：
                        {
                            "total_score": 综合评分（0-10的整数）,
                            "dimensions": {
                                "communication": 沟通表达得分,
                                "logic": 逻辑思维得分,
                                "culture_fit": 文化契合度得分,
                                "overall": 综合推荐得分
                            },
                            "final_decision": "STRONG_HIRE 或 HIRE 或 NO_HIRE",
                            "summary": "HR面评估总结（2-3句话）"
                        }
                        """)
                .user("""
                        你正在进行 HR 面试（第三轮终面）。

                        候选人信息：%s

                        笔试成绩：%s

                        一面技术面试结果：%s

                        二面技术面试结果：%s

                        请综合以上信息进行 HR 面评估，并给出最终录用建议。
                        """.formatted(resumeInfo, answerScore,
                        firstResult.isEmpty() ? "暂无数据" : firstResult,
                        secondResult.isEmpty() ? "暂无数据" : secondResult))
                .call()
                .content();

        log.info("[HITL: HR面试节点] AI预填完成, 等待人工确认");

        Map<String, Object> result = new HashMap<>();
        result.put("hr_prefill", hrPrefill);
        result.put("hr_result", hrPrefill);
        result.put("hr_decision", "");
        result.put("hr_comment", "");
        result.put("status", ResumeStatusEnum.HR_INTERVIEWED.getCode());
        return CompletableFuture.completedFuture(result);
    }

    @Override
    public Optional<InterruptionMetadata> interrupt(String nodeId, OverAllState state, RunnableConfig config) {
        boolean hasDecision = state.value("hr_decision")
                .map(v -> !v.toString().isEmpty())
                .orElse(false);

        if (hasDecision) {
            log.info("[HITL: HR面试节点] 已收到人工决策: {}, 放行",
                    state.value("hr_decision").orElse("unknown"));
            return Optional.empty();
        }

        String hrPrefill = state.value("hr_prefill").map(Object::toString).orElse("");
        String hrResult = state.value("hr_result").map(Object::toString).orElse("");

        log.info("[HITL: HR面试节点] 等待HR确认面试结果...");

        return Optional.of(InterruptionMetadata.builder(nodeId, state)
                .addMetadata("message", "等待HR确认面试结果...")
                .addMetadata("node", nodeId)
                .addMetadata("hr_prefill", hrPrefill)
                .addMetadata("hr_result", hrResult)
                .build());
    }
}
