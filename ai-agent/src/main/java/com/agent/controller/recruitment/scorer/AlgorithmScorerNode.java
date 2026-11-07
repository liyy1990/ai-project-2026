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
 * @Description: 算法岗位评分 节点
 * @Version 1.0
 */
@Slf4j
public class AlgorithmScorerNode implements NodeAction {

    private DashScopeChatModel chatModel;

    public AlgorithmScorerNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String resumeInfo = state.value("resumeInfo").map(Object::toString).orElse("");
        String candidateName = state.value("candidateName").map(Object::toString).orElse("候选人");

        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String scoreResult = chatClient.prompt()
                .system("""
                        你是一位算法专家（P8 级别），精通机器学习和大规模算法系统。

                        请从以下维度对候选人进行评分（每项 0-100 分）：
                        1. 机器学习基础（LR/SVM/决策树/集成/XGBoost）
                        2. 深度学习框架（PyTorch/TensorFlow/JAX）
                        3. 推荐系统架构（召回/排序/重排）
                        4. 分布式训练和推理优化
                        5. 数学功底（线性代数/概率统计/最优化）

                        请严格按照以下 JSON 格式输出，不要包含其他文本：
                        {
                            "total_score": 综合技能分（0-100的整数）,
                            "dimensions": {
                                "ml_base": 机器学习基础得分,
                                "dl_framework": 深度学习框架得分,
                                "recsys": 推荐系统得分,
                                "distributed": 分布式训练得分,
                                "math": 数学功底得分
                            },
                            "strengths": "核心优势（1-2句话）",
                            "weaknesses": "不足之处（1-2句话）"
                        }
                        """)
                .user("请对以下候选人简历进行算法岗位技能评分：\n\n" + resumeInfo)
                .call()
                .content();

        int skillScore = extractScore(scoreResult);
        log.info("[算法岗位评分节点] 评分完成，综合分：{}", skillScore);

        return Map.of("skill_score", skillScore,
                "skill_detail", scoreResult,
                "candidateName", candidateName,
                "status", ResumeStatusEnum.ALGORITHM_SCORED.getCode());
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
            log.warn("[算法评分] 解析分数失败，使用默认值 50");
        }
        return 50;
    }
}
