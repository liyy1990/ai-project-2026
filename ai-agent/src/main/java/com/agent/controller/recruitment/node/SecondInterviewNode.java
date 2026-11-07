package com.agent.controller.recruitment.node;

import com.agent.common.enums.ResumeStatusEnum;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;

import java.util.Map;

/**
 * @Author LiYuanYuan
 * @Description: 二面技术面试 节点
 * @Version 1.0
 */
@Slf4j
public class SecondInterviewNode implements NodeAction {

    private DashScopeChatModel chatModel;

    public SecondInterviewNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String firstResult = state.value("first_result").map(Object::toString).orElse("");
        String answerScore = state.value("answer_score").map(Object::toString).orElse("");

        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String result = chatClient.prompt()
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
                        """.formatted(
                        state.value("targetPosition").map(Object::toString).orElse("通用岗位"),
                        resumeInfo, answerScore,
                        firstResult.isEmpty() ? "暂无数据" : firstResult))
                .call()
                .content();

        log.info("[二面节点] 终面结果: {}", result);

        return Map.of(
                "second_result", result,
                "status", ResumeStatusEnum.SECOND_INTERVIEWED.getCode()
        );
    }
}
