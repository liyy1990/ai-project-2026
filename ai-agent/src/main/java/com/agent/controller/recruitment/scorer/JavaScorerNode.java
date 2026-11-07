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
 * @Description: Java岗位评分 节点
 * @Version 1.0
 */
@Slf4j
public class JavaScorerNode implements NodeAction {

    private DashScopeChatModel chatModel;

    public JavaScorerNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {

        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String candidateName = state.value("candidateName").map(Object::toString).orElse("候选人");

        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String scoreResult = chatClient.prompt()
                .system("""
                        你是一位资深 Java 技术专家（P8+级别），拥有 10 年以上大型分布式系统开发经验。

                        请从以下维度对候选人进行评分（每项 0-100 分）：
                        1. Java 基础和 JVM 原理
                        2. 框架掌握深度（Spring Boot/Spring Cloud/MyBatis 等）
                        3. 分布式系统设计能力
                        4. 数据库和缓存优化（MySQL/Redis/MongoDB 等）
                        5. 工程化和代码质量意识

                        请严格按照以下 JSON 格式输出，不要包含其他文本：
                        {
                            "total_score": 综合技能分（0-100的整数）,
                            "dimensions": {
                                "java_base": Java基础得分,
                                "framework": 框架掌握得分,
                                "distributed": 分布式设计得分,
                                "database": 数据库缓存得分,
                                "engineering": 工程化质量得分
                            },
                            "strengths": "核心优势（1-2句话）",
                            "weaknesses": "不足之处（1-2句话）"
                        }
                        """)
                .user("请对以下候选人简历进行 Java 后端技能评分：\n\n" + resumeInfo)
                .call()
                .content();

        int skillScore = extractScore(scoreResult);
        log.info("[Java岗位评分节点] 后端技能评分完成，综合分：{}", skillScore);

        return Map.of("skill_score", skillScore,
                "skill_detail", scoreResult,
                "candidateName", candidateName,
                "status", ResumeStatusEnum.JAVA_SCORED.getCode());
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
            log.warn("[Java评分] 解析分数失败，使用默认值 50");
        }
        return 50;
    }
}
