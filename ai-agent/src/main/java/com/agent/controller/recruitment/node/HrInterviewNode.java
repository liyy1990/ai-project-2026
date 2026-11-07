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
 * @Description: HR面试节点
 * @Version 1.0
 */
@Slf4j
public class HrInterviewNode implements NodeAction {

    private DashScopeChatModel chatModel;

    public HrInterviewNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String answerScore = state.value("answer_score").map(Object::toString).orElse("");
        String firstResult = state.value("first_result").map(Object::toString).orElse("");
        String secondResult = state.value("second_result").map(Object::toString).orElse("");

        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String hrResult = chatClient.prompt()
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

        log.info("[HR面试节点] 面试结果：{}", hrResult);

        return Map.of(
                "hr_result", hrResult,
                "final_result", hrResult,
                "status", ResumeStatusEnum.HR_INTERVIEWED.getCode()
        );
    }
}
