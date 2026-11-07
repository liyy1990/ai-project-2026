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
public class BackgroundDecisionHitlNode implements AsyncNodeActionWithConfig, InterruptableAction {

    private final DashScopeChatModel chatModel;

    public BackgroundDecisionHitlNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public CompletableFuture<Map<String, Object>> apply(OverAllState state, RunnableConfig config) {
        Optional<Object> existingDecision = state.value("bg_decision");

        if (existingDecision.isPresent()) {
            String prefill = state.value("bg_prefill").map(Object::toString).orElse("");
            String finalResult = state.value("bg_result").map(Object::toString).orElse(prefill);
            String comment = state.value("bg_comment").map(Object::toString).orElse("");
            String decision = state.value("bg_decision").map(Object::toString).orElse("pass");

            log.info("[HITL: 背景调查节点] 人工确认完成, decision={}", decision);

            Map<String, Object> result = new HashMap<>();
            result.put("bg_result", finalResult);
            result.put("bg_comment", comment);
            result.put("bg_decision", decision);
            result.put("status", ResumeStatusEnum.HR_INTERVIEWED.getCode());
            return CompletableFuture.completedFuture(result);
        }

        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String firstResult = state.value("first_result").map(Object::toString).orElse("");
        String secondResult = state.value("second_result").map(Object::toString).orElse("");
        String hrResult = state.value("hr_result").map(Object::toString).orElse("");

        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String bgPrefill = chatClient.prompt()
                .system("""
                        你是一位资深的背景调查专员，负责对候选人进行录用前的模拟背景调查。

                        背景调查维度：
                        1. 工作经历真实性（公司、岗位、任职时间是否属实）
                        2. 学历背景真实性（院校、专业、学历是否属实）
                        3. 项目经验真实性（项目规模、职责、成果是否属实）
                        4. 离职原因合理性（是否存在劳动纠纷或负面记录）
                        5. 候选人风险评估（竞业限制、诚信记录等潜在风险）

                        请严格按照以下 JSON 格式输出，不要包含其他文本：
                        {
                            "background_score": 0-10之间的整数评分,
                            "findings": "调查发现（逐条列出核实结果及异常点）",
                            "recommendation": "PASS 或 FAIL",
                            "summary": "背调总结（2-3句话，综合说明是否建议录用）"
                        }
                        """)
                .user("""
                        请结合以下信息对候选人进行模拟背景调查：

                        【候选人简历信息】
                        %s

                        【一面技术面试结果】
                        %s

                        【二面技术面试结果】
                        %s

                        【HR面试结果】
                        %s

                        请综合以上信息，对候选人的公司/学历/项目真实性、离职原因及潜在风险进行评估。
                        综合评分 >= 7 且无重大风险建议 PASS，否则建议 FAIL。
                        """.formatted(
                        resumeInfo,
                        firstResult.isEmpty() ? "暂无数据" : firstResult,
                        secondResult.isEmpty() ? "暂无数据" : secondResult,
                        hrResult.isEmpty() ? "暂无数据" : hrResult))
                .call()
                .content();

        log.info("[HITL: 背景调查节点] AI预填完成, 等待人工确认");

        Map<String, Object> result = new HashMap<>();
        result.put("bg_prefill", bgPrefill);
        result.put("bg_result", bgPrefill);
        result.put("bg_decision", "");
        result.put("bg_comment", "");
        result.put("status", ResumeStatusEnum.HR_INTERVIEWED.getCode());
        return CompletableFuture.completedFuture(result);
    }

    @Override
    public Optional<InterruptionMetadata> interrupt(String nodeId, OverAllState state, RunnableConfig config) {
        boolean hasDecision = state.value("bg_decision")
                .map(v -> !v.toString().isEmpty())
                .orElse(false);

        if (hasDecision) {
            log.info("[HITL: 背景调查节点] 已收到人工决策: {}, 放行",
                    state.value("bg_decision").orElse("unknown"));
            return Optional.empty();
        }

        String bgPrefill = state.value("bg_prefill").map(Object::toString).orElse("");
        String bgResult = state.value("bg_result").map(Object::toString).orElse("");

        log.info("[HITL: 背景调查节点] 等待HR确认背景调查结果...");

        return Optional.of(InterruptionMetadata.builder(nodeId, state)
                .addMetadata("message", "等待HR确认背景调查结果...")
                .addMetadata("node", nodeId)
                .addMetadata("bg_prefill", bgPrefill)
                .addMetadata("bg_result", bgResult)
                .build());
    }
}
