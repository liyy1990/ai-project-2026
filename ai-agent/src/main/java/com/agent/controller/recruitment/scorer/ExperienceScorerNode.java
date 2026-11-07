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
 * @Description: 过往经验评分 节点
 * @Version 1.0
 */
@Slf4j
public class ExperienceScorerNode implements NodeAction {

    private DashScopeChatModel chatModel;

    public ExperienceScorerNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");

        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String scoreResult = chatClient.prompt()
                .system("""
                        你是一位资深 HR 专家，擅长评估候选人的工作经验。

                        请从以下维度对候选人进行评分（每项 0-100 分）：
                        1. 工作经历相关性
                        2. 项目复杂度与规模
                        3. 职级成长轨迹
                        4. 行业经验匹配度
                        5. 工作稳定性

                        请严格按照以下 JSON 格式输出，不要包含其他文本：
                        {
                            "total_score": 综合经验分（0-100的整数）,
                            "dimensions": {
                                "relevance": 经历相关性得分,
                                "complexity": 项目复杂度得分,
                                "growth": 职级成长得分,
                                "industry_match": 行业匹配得分,
                                "stability": 稳定性得分
                            },
                            "highlights": "关键亮点（1-2句话）",
                            "risks": "风险点（1-2句话）"
                        }
                        """)
                .user("请对以下候选人简历进行工作经验评分：\n\n" + resumeInfo)
                .call()
                .content();

        int experienceScore = extractScore(scoreResult);
        log.info("[过往经验评分节点] 评分完成，综合分：{}", experienceScore);

        return Map.of(
                "experience_score", experienceScore,
                "experience_detail", scoreResult,
                "status", ResumeStatusEnum.EXPERIENCE_SCORED.getCode()
        );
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
            log.warn("[经验评分] 解析分数失败，使用默认值 50");
        }
        return 50;
    }
}
