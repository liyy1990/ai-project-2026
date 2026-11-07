package com.agent.controller.recruitment.node;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.KeyStrategy;
import com.alibaba.cloud.ai.graph.KeyStrategyFactory;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.action.AsyncNodeAction;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.alibaba.cloud.ai.graph.state.strategy.AppendStrategy;
import com.alibaba.cloud.ai.graph.state.strategy.ReplaceStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.agent.common.enums.RecruitmentNode.*;
import static com.alibaba.cloud.ai.graph.action.AsyncNodeAction.node_async;

@Slf4j
@Service
public class HrRecruitmentNodes {

    public KeyStrategyFactory createSubKeyStrategy() {
        KeyStrategyFactory subKeyStrategy = () -> Map.ofEntries(
                Map.entry("status", new ReplaceStrategy()),
                Map.entry("input", new ReplaceStrategy()),
                Map.entry("userName", new ReplaceStrategy()),
                Map.entry("resume", new ReplaceStrategy()),
                Map.entry("resumeObj", new ReplaceStrategy()),
                Map.entry("resumeText", new ReplaceStrategy()),
                Map.entry("resume_text", new ReplaceStrategy()),
                Map.entry("resumeFileId", new ReplaceStrategy()),
                Map.entry("resumeFileName", new ReplaceStrategy()),
                Map.entry("candidateName", new ReplaceStrategy()),
                Map.entry("resumeInfo", new ReplaceStrategy()),
                Map.entry("targetPosition", new ReplaceStrategy()),
                Map.entry("target_position", new ReplaceStrategy()),
                Map.entry("candidate_name", new ReplaceStrategy()),
                Map.entry("skill_score", new ReplaceStrategy()),
                Map.entry("experience_score", new ReplaceStrategy()),
                Map.entry("culture_score", new ReplaceStrategy()),
                Map.entry("parallel_scores", new ReplaceStrategy()),
                Map.entry("score_grade", new ReplaceStrategy()),
                Map.entry("scoreGrade", new ReplaceStrategy()),
                Map.entry("score_summary", new ReplaceStrategy()),
                Map.entry("score_approved", new ReplaceStrategy()),
                Map.entry("score_decision", new ReplaceStrategy()),
                Map.entry("score_comment", new ReplaceStrategy()),
                Map.entry("interview_questions", new ReplaceStrategy()),
                Map.entry("first_prefill", new ReplaceStrategy()),
                Map.entry("first_result", new ReplaceStrategy()),
                Map.entry("first_decision", new ReplaceStrategy()),
                Map.entry("first_comment", new ReplaceStrategy()),
                Map.entry("second_prefill", new ReplaceStrategy()),
                Map.entry("second_result", new ReplaceStrategy()),
                Map.entry("second_decision", new ReplaceStrategy()),
                Map.entry("second_comment", new ReplaceStrategy()),
                Map.entry("hr_prefill", new ReplaceStrategy()),
                Map.entry("hr_result", new ReplaceStrategy()),
                Map.entry("hr_decision", new ReplaceStrategy()),
                Map.entry("hr_comment", new ReplaceStrategy()),
                Map.entry("bg_prefill", new ReplaceStrategy()),
                Map.entry("bg_result", new ReplaceStrategy()),
                Map.entry("bg_decision", new ReplaceStrategy()),
                Map.entry("bg_comment", new ReplaceStrategy()),
                Map.entry("offer_comment", new ReplaceStrategy()),
                Map.entry("answer_score", new ReplaceStrategy()),
                Map.entry("messages", new AppendStrategy())
        );
        return subKeyStrategy;
    }

    public KeyStrategyFactory createMainKeyStrategy() {
        Map<String, KeyStrategy> subStrategies = createSubKeyStrategy().apply();
        Map<String, KeyStrategy> mainOnlyStrategies = Map.ofEntries(
                Map.entry("screeningResult", new ReplaceStrategy()),
                Map.entry("screening_decision", new ReplaceStrategy()),
                Map.entry("approve_result", new ReplaceStrategy()),
                Map.entry("approval_opinion", new ReplaceStrategy()),
                Map.entry("next_node", new ReplaceStrategy()),
                Map.entry("candidate_status", new ReplaceStrategy()),
                Map.entry("candidate_answers", new ReplaceStrategy()),
                Map.entry("answer_grade", new ReplaceStrategy()),
                Map.entry("answer_feedback", new ReplaceStrategy()),
                Map.entry("score_pass", new ReplaceStrategy()),
                Map.entry("tech_result", new ReplaceStrategy()),
                Map.entry("final_result", new ReplaceStrategy()),
                Map.entry("offer_content", new ReplaceStrategy()),
                Map.entry("offer_content_modified", new ReplaceStrategy()),
                Map.entry("offer_approved", new ReplaceStrategy()),
                Map.entry("offerMsg", new ReplaceStrategy()),
                Map.entry("rejectMsg", new ReplaceStrategy()),
                Map.entry("rejectionReason", new ReplaceStrategy()),
                Map.entry("rejection_reason", new ReplaceStrategy()),
                Map.entry("rejectionMessage", new ReplaceStrategy()),
                Map.entry("final_decision", new ReplaceStrategy()),
                Map.entry("stage", new ReplaceStrategy())
        );
        return () -> {
            Map<String, KeyStrategy> merged = new LinkedHashMap<>(subStrategies);
            merged.putAll(mainOnlyStrategies);
            return Collections.unmodifiableMap(merged);
        };
    }

    public StateGraph addMainGraphNodes(KeyStrategyFactory mainKeyStrategy,
                                        AsyncNodeAction generateQuestions, AsyncNodeAction sendQuestions,
                                        AsyncNodeAction parseResume, AsyncNodeAction screenResume,
                                        AsyncNodeAction answerScore,
                                        AsyncNodeAction frontendScorer, AsyncNodeAction javaScorer,
                                        AsyncNodeAction algorithmScorer,
                                        AsyncNodeAction experienceScorer, AsyncNodeAction cultureScorer,
                                        AsyncNodeAction scoreAggregator,
                                        AsyncNodeAction offerGenerator, AsyncNodeAction sendOffer,
                                        AsyncNodeAction sendRejection,
                                        DashScopeChatModel chatModel) throws GraphStateException {
        StateGraph mainGraphNode = new StateGraph("HrGraph", mainKeyStrategy)
                .addNode(PARSE_RESUME.getNode(), parseResume)
                .addNode(SCREEN_RESUME.getNode(), screenResume)
                .addNode("scorer_router_node", node_async(state -> java.util.Map.of()))
                .addNode(FRONTEND_SCORER.getNode(), frontendScorer)
                .addNode(JAVA_SCORER.getNode(), javaScorer)
                .addNode(ALGORITHM_SCORER.getNode(), algorithmScorer)
                .addNode(EXPERIENCE_SCORER.getNode(), experienceScorer)
                .addNode(CULTURE_SCORER.getNode(), cultureScorer)
                .addNode(SCORE_AGGREGATOR.getNode(), scoreAggregator)
                .addNode(SCORE_APPROVAL.getNode(), new ScoreApprovalHitlNode())
                .addNode(GEN_QUESTIONS.getNode(), generateQuestions)
                .addNode(SEND_QUESTIONS.getNode(), sendQuestions)
                .addNode(CANDIDATE_SUBMIT.getNode(), new CandidateSubmitHitlNode())
                .addNode(ANSWER_SCORE.getNode(), answerScore)
                .addNode(FIRST_INTERVIEW.getNode(), new FirstInterviewHitlNode(chatModel))
                .addNode(SECOND_INTERVIEW.getNode(), new SecondInterviewHitlNode(chatModel))
                .addNode(HR_INTERVIEW.getNode(), new HrInterviewHitlNode(chatModel))
                .addNode(BACKGROUND_DECISION.getNode(), new BackgroundDecisionHitlNode(chatModel))
                .addNode(OFFER_GENERATOR.getNode(), offerGenerator)
                .addNode(OFFER_APPROVAL.getNode(), new OfferApprovalHitlNode())
                .addNode(SEND_OFFER.getNode(), sendOffer)
                .addNode(SEND_REJECTION.getNode(), sendRejection);
        return mainGraphNode;
    }
}
