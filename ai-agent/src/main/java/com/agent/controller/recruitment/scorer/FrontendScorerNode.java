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
 * @Description: 前端岗位评分 节点
 *              对前端岗位候选人进行技能维度评分
 * @Version 1.0
 */
@Slf4j
public class FrontendScorerNode implements NodeAction {

    private DashScopeChatModel chatModel;

    public FrontendScorerNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    /**
     * NodeAction + ChatClient 直接调用
     * @param state
     * @return
     * @throws Exception
     */
    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String candidateName = state.value("candidateName").map(Object::toString).orElse("");

        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String scoreResult = chatClient.prompt()
                .system("""
                        你是一位前端技术专家（P8+级别），精通现代前端技术栈。

                        请从以下维度对候选人进行评分（每项 0-100 分）：
                        1. JavaScript/TypeScript 语言深度
                        2. 框架原理掌握度（React/Vue/Angular）
                        3. 工程化能力（Webpack/Vite/Monorepo）
                        4. 前端性能优化经验
                        5. CSS 布局和动画能力

                        请严格按照以下 JSON 格式输出，不要包含其他文本：
                        {
                            "total_score": 综合技能分（0-100的整数）,
                            "dimensions": {
                                "language": JavaScript/TypeScript得分,
                                "framework": 框架原理得分,
                                "engineering": 工程化能力得分,
                                "performance": 性能优化得分,
                                "css": CSS布局动画得分
                            },
                            "strengths": "核心优势（1-2句话）",
                            "weaknesses": "不足之处（1-2句话）"
                        }
                        """)
                .user("请对以下候选人简历进行前端技能评分：\n\n" + resumeInfo)
                .call()
                .content();

        int skillScore = extractScore(scoreResult);
        log.info("[前端岗位评分节点] 前端技能评分完成，综合分：{}", skillScore);
        return Map.of("skill_score", skillScore,
                "skill_detail", scoreResult,
                "candidateName", candidateName,
                "status", ResumeStatusEnum.FEND_SCORED.getCode());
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
            log.warn("[前端评分] 解析分数失败，使用默认值 50");
        }
        return 50;
    }
}
