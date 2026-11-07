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
 * @Description: 笔试问题答案评分 节点
 * @Version 1.0
 */
@Slf4j
public class AnswerScoreNode implements NodeAction {
    //todo 笔试答案评分阈值 默认60分； 测试使用 先设置为0分，后续根据需求调整
    private static final int PASS_THRESHOLD = 0;
    private DashScopeChatModel chatModel;

    public AnswerScoreNode(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String interview_questions = state.value("interview_questions").map(Object::toString).orElse("");
        String interview_answers = state.value("candidate_answers").map(Object::toString).orElse("");
        String candidateName = state.value("candidateName").map(Object::toString).orElse("候选人");
        String targetPosition = state.value("targetPosition").map(Object::toString).orElse("通用岗位");

        log.info("[笔试问题答案评分] 开始评估候选人【{}】的笔试答案", candidateName);

        if (null == interview_answers || interview_answers.trim().isEmpty()) {
            log.info("[笔试问题答案评分] 候选人【{}】的笔试答案为空,直接判定不通过", candidateName);
            return Map.of(
                    "answer_score", 0,
                    "answer_grade", "F",
                    "answer_feedback", "未提交任何答案,直接判定不通过",
                    "score_pass", "fail",
                    "status", ResumeStatusEnum.ANSWER_SCORED.getCode());

        }
        ChatClient chatClient = ChatClient.builder(chatModel).build();
        String answerEvaluation = chatClient.prompt()
                .system("""
                        你是一位资深技术面试官，负责评估候选人的笔试/面试题作答质量。

                        请严格按照以下标准评分：

                        ## 评分维度（总分 100 分）
                        1. **技术准确性 (40分)**：回答是否正确、是否有技术深度
                        2. **逻辑清晰度 (25分)**：思路是否清晰、结构是否合理
                        3. **完整性 (20分)**：是否完整回答了问题的各个方面
                        4. **表达质量 (15分)**：语言表达、专业术语使用

                        ## 输出格式（严格 JSON 格式，不要输出其他内容）
                        {
                            "total_score": 总分，类型：数字,
                            "technical_accuracy": 技术准确性，类型：数字,
                            "logic_clarity": 逻辑清晰度，类型：数字,
                            "completeness": 完整性，类型：数字,
                            "expression_quality": 表达质量，类型：数字,
                            "grade": "等级，类型：字符串，四个等级：A/B/C/D",
                            "feedback": "反馈意见，类型：字符串，长度：2-3句话的综合评价",
                            "strengths": "优势，类型：数组，元素为字符串，每个元素为一个优点",
                            "weaknesses": "需要提升的方面，类型：数组，元素为字符串，每个元素为一个需要提升的方面"
                        }
                        """)
                .user("""
                        请评估以下候选人【%s】针对【%s】岗位的笔试作答：

                        === 出题内容 ===
                        %s
                        === 候选人答案 ===
                        %s
                        请给出评分结果。
                        """.formatted(candidateName, targetPosition,
                        interview_questions.length() > 500 ? interview_questions.substring(0, 500) + "..." : interview_questions,
                        interview_answers.length() > 500 ? interview_answers.substring(0, 500) + "..." : interview_answers))
                .call()
                .content();

        // 从 AI 回复中提取分数（容错处理）
        int totalScore = extractScore(answerEvaluation);
        String grade = determineGrade(totalScore);
        boolean passed = totalScore >= PASS_THRESHOLD;

        log.info("[笔试问题答案评分] 候选人【{}】的笔试答案总分为:{}，等级为:{}，是否通过:{}",
                candidateName, totalScore, grade, passed ? "是" : "否");

        return Map.of("answer_score", totalScore + "",
                "answer_grade", grade,
                "answer_feedback", answerEvaluation.length() > 200 ?
                        answerEvaluation.substring(0, 200) + "..." : answerEvaluation,
                "score_pass", passed ? "pass" : "fail",
                "status", ResumeStatusEnum.ANSWER_SCORED.getCode());
    }

    /**
     * 从 返回的文本中提取分数
     */
    private int extractScore(String text) {
        try {
            // 尝试匹配 JSON 中的 total_score
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("\"total_score\"\\s*:\\s*(\\d+)").matcher(text);
            if (m.find()) {
                return Integer.parseInt(m.group(1));
            }
            // 兜底：找第一个两位数以上的数字
            java.util.regex.Matcher m2 = java.util.regex.Pattern.compile("(\\d{2,3})").matcher(text);
            if (m2.find()) {
                int score = Integer.parseInt(m2.group(1));
                return Math.min(Math.max(score, 0), 100); // clamp 到 0-100
            }
        } catch (Exception e) {
            log.warn("[笔试评分] 解析分数失败，使用默认值 60");
        }
        return 60; // 默认给个中等分数
    }

    /**
     * 根据分数确定等级
     */
    private String determineGrade(int score) {
        if (score >= 90) return "A";
        if (score >= 80) return "B";
        if (score >= 60) return "C";
        return "D";

    }

}
