package com.agent.controller.recruitment.scorer;

import com.agent.common.enums.ResumeStatusEnum;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;

import java.util.Map;

/**
 * @Author LiYuanYuan
 * @Description: 文化契合度评分 节点
 *               评估候选人与公司文化的契合程度
 * @Version 1.0
 */
@Slf4j
public class CultureScorerNode implements NodeAction {

    private DashScopeChatModel chatModel;

    public CultureScorerNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String candidateName = state.value("candidateName").map(Object::toString).orElse("候选人");

        ChatClient chatClient = ChatClient.builder(chatModel).build();

        String scoreResult = chatClient.prompt()
                .system("""
                        你是一位组织行为学专家，擅长评估候选人与公司文化的契合度。

                        请从以下维度对候选人进行评分（每项 0-100 分）：
                        1. 沟通表达风格
                        2. 团队协作倾向
                        3. 价值观匹配度
                        4. 职业发展目标一致性
                        5. 适应能力与学习意愿

                        请严格按照以下 JSON 格式输出，不要包含其他文本：
                        {
                            "total_score": 综合文化契合度分（0-100的整数）,
                            "dimensions": {
                                "communication": 沟通表达得分,
                                "teamwork": 团队协作得分,
                                "values": 价值观匹配得分,
                                "career_goal": 职业目标一致性得分,
                                "adaptability": 适应能力得分
                            },
                            "observations": "关键观察点（1-2句话）"
                        }
                        """)
                .user("请对以下候选人简历进行文化契合度评分：\n\n" + resumeInfo)
                .call()
                .content();

        int cultureScore = extractScore(scoreResult);
        log.info("[文化契合度评分节点] 评分完成，综合分：{}", cultureScore);

        return Map.of("culture_score", cultureScore,
                "culture_detail", scoreResult,
                "candidateName", candidateName,
                "status", ResumeStatusEnum.CULTURE_SCORED.getCode());
    }

    /**
     * 从 JSON 格式的评分结果中提取总分
     */
    private int extractScore(String text) {
        try {
            java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                    "\"total_score\"\\s*:\\s*(\\d+)").matcher(text);
            if (m.find()) {
                return Integer.parseInt(m.group(1));
            }
        } catch (Exception e) {
            log.warn("[文化评分] 解析分数失败，使用默认值 50");
        }
        return 50;
    }
}
