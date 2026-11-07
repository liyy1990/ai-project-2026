package com.agent.common.enums;

import com.agent.controller.recruitment.node.*;
import com.agent.controller.recruitment.node.OfferApprovalHitlNode;
import com.agent.controller.recruitment.node.ScoreApprovalHitlNode;
import com.agent.controller.recruitment.scorer.*;
import lombok.Getter;

/**
 * @Author LiYuanYuan
 * @Description: HR招聘节点枚举
 * @Version 1.0
 */

@Getter
public enum RecruitmentNode {
    // 解析简历
    PARSE_RESUME("parse_resume", ParseResumeNode.class, "parse_resume_node", "解析简历节点"),
    SCREEN_RESUME("screen_resume", ScreenResumeNode.class, "screen_resume_node", "筛选简历节点"),

    //岗位评分
    FRONTEND_SCORER("frontend_scorer", FrontendScorerNode.class, "frontend_scorer_node", "前端岗位评分节点"),
    JAVA_SCORER("java_scorer", JavaScorerNode.class, "java_scorer_node", "Java岗位评分节点"),
    ALGORITHM_SCORER("algorithm_scorer", AlgorithmScorerNode.class, "algorithm_scorer_node", "算法岗位评分节点"),
    EXPERIENCE_SCORER("experience_scorer", ExperienceScorerNode.class, "experience_scorer_node", "经验评分节点"),
    CULTURE_SCORER("culture_scorer", CultureScorerNode.class, "culture_scorer_node", "文化契合度评分节点"),
    SCORE_AGGREGATOR("score_aggregator", ScoreAggregatorNode.class, "score_aggregator_node", "评分汇总节点"),

    // 评分汇总节点-HITL
    SCORE_APPROVAL("score_approval", ScoreApprovalHitlNode.class,"score_approval_node", "评分汇总节点-HITL确认"),

    //笔试
    GEN_QUESTIONS("gen_questions", GenerateQuestionsNode.class, "gen_questions_node", "出题节点"),
    SEND_QUESTIONS("send_questions", SendQuestionsNode.class, "send_questions_node", "笔试发送节点"),
    // 候选人提交笔试答案节点-HITL
    CANDIDATE_SUBMIT("candidate_submit", CandidateSubmitHitlNode.class, "candidate_submit_node", "候选人提交笔试答案节点"),
    ANSWER_SCORE("answer_score", AnswerScoreNode.class, "answer_score_node", "笔试答案评分节点"),

    //面试
    // 第一轮面试节点-HITL
    FIRST_INTERVIEW("first_interview", FirstInterviewNode.class, "first_interview_node", "第一轮面试节点"),
    // 第二轮面试节点-HITL
    SECOND_INTERVIEW("second_interview", SecondInterviewNode.class, "second_interview_node", "第二轮面试节点"),
    // HR面试节点-HITL
    HR_INTERVIEW("hr_interview", HrInterviewNode.class, "hr_interview_node", "HR面试节点"),
    // 背景调查决策节点-HITL
    BACKGROUND_DECISION("background_decision", null, "background_decision_node", "背景调查决策节点"),

    //offer
    OFFER_GENERATOR("offer_generator", OfferGeneratorNode.class, "offer_generator_node", "生成offer节点"),
    // offer节点-HITL
    OFFER_APPROVAL("offer_approval", OfferApprovalHitlNode.class, "offer_approval_node", "offer节点-人工确认"),
    SEND_OFFER("send_offer", SendOfferNode.class, "send_offer_node", "发送offer节点"),
    SEND_REJECTION("send_rejection", SendRejectionNode.class, "send_rejection_node", "发送拒绝节点"),

    ;

    RecruitmentNode(String code, Class<?> nodeClass, String node, String nodeDesc) {
        this.code = code;
        this.nodeClass = nodeClass;
        this.node = node;
        this.nodeDesc = nodeDesc;

    }

    private String code;
    private String node;
    private String nodeDesc;
    private Class<?> nodeClass;

    public static RecruitmentNode getByNode(String node) {
        for (RecruitmentNode value : RecruitmentNode.values()) {
            if (node.equals(value.getNode())) {
                return value;
            }
        }
        return SEND_REJECTION;
    }
}
