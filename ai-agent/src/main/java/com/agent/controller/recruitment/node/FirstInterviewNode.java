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
 * @Description: 技术面试节点
 * @Version 1.0
 */
@Slf4j
public class FirstInterviewNode implements NodeAction {

    private DashScopeChatModel chatModel;

    public FirstInterviewNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String targetPosition = state.value("targetPosition")
                .map(Object::toString).orElse("通用岗位");
        String answerScore = state.value("answer_score").map(Object::toString).orElse("");

        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String firstResult = chatClient.prompt()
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

        log.info("[一面节点] 技术面试结果: {}", firstResult);

        return Map.of(
                "first_result", firstResult,
                "targetPosition", targetPosition,
                "answerScore", answerScore,
                "status", ResumeStatusEnum.FIRST_INTERVIEWED.getCode()
        );
    }
}
