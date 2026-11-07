package com.agent.controller.recruitment.workflow;

import com.agent.controller.recruitment.node.*;
import com.agent.controller.recruitment.scorer.*;
import com.agent.controller.recruitment.service.ResumeVectorService;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.*;
import com.alibaba.cloud.ai.graph.checkpoint.BaseCheckpointSaver;
import com.alibaba.cloud.ai.graph.checkpoint.config.SaverConfig;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

import static com.agent.common.enums.RecruitmentNode.*;
import static com.agent.common.enums.ApproveEnum.*;
import static com.alibaba.cloud.ai.graph.action.AsyncEdgeAction.edge_async;
import static com.alibaba.cloud.ai.graph.action.AsyncNodeAction.node_async;

@Slf4j
@Configuration
public class HrRecruitmentWorkflow {

    private final DashScopeChatModel chatModel;
    private final BaseCheckpointSaver checkpointSaver;
    private final ResumeVectorService resumeVectorService;

    public HrRecruitmentWorkflow(DashScopeChatModel chatModel,
                                 BaseCheckpointSaver checkpointSaver,
                                 ResumeVectorService resumeVectorService) {
        this.chatModel = chatModel;
        this.checkpointSaver = checkpointSaver;
        this.resumeVectorService = resumeVectorService;
    }

    @Bean("hrRecruitmentGraph")
    public CompiledGraph buildWorkFlow() throws GraphStateException {


        HrRecruitmentNodes hrRecruitmentNodes = new HrRecruitmentNodes();

        // 简历解析（从向量库读取用户选择的简历）+筛选
        var parseResume = node_async(new ParseResumeNode(chatModel, resumeVectorService));
        var screenResume = node_async(new ScreenResumeNode());

        // 简历深度评分
        var frontendScorer = node_async(new FrontendScorerNode(chatModel));
        var javaScorer = node_async(new JavaScorerNode(chatModel));
        var algorithmScorer = node_async(new AlgorithmScorerNode(chatModel));
        var experienceScorer = node_async(new ExperienceScorerNode(chatModel));
        var cultureScorer = node_async(new CultureScorerNode(chatModel));
        var scoreAggregator = node_async(new ScoreAggregatorNode());

        // 笔试
        var generateQuestions = node_async(new GenerateQuestionsNode(chatModel));
        var sendQuestions = node_async(new SendQuestionsNode());
        var answerScore = node_async(new AnswerScoreNode(chatModel));

        // 发送offer+拒绝
        var offerGenerator = node_async(new OfferGeneratorNode(chatModel));
        var sendRejection = node_async(new SendRejectionNode());
        var sendOffer = node_async(new SendOfferNode());


        KeyStrategyFactory mainKeyStrategy = hrRecruitmentNodes.createMainKeyStrategy();

        StateGraph mainGraphNodes = hrRecruitmentNodes.addMainGraphNodes(
                mainKeyStrategy,
                generateQuestions, sendQuestions, parseResume, screenResume, answerScore,
                frontendScorer, javaScorer, algorithmScorer,
                experienceScorer, cultureScorer, scoreAggregator,
                offerGenerator, sendOffer, sendRejection,
                chatModel);

        StateGraph mainGraph = createMainGraphWorkflow(mainGraphNodes);

        log.info("HR 招聘全流程工作流构建完成！");

        // 保存工作流状态
        SaverConfig saverConfig = new SaverConfig();
        saverConfig.register(checkpointSaver);

        CompileConfig compileConfig = CompileConfig.builder()
                .saverConfig(saverConfig)
                .recursionLimit(30)
                .build();

        CompiledGraph compiledGraph = mainGraph.compile(compileConfig);
        printArchitecture(compiledGraph);
        return compiledGraph;
    }

    private StateGraph createMainGraphWorkflow(StateGraph mainGraph) throws GraphStateException {

        mainGraph.addEdge(StateGraph.START, PARSE_RESUME.getNode());
        mainGraph.addEdge(PARSE_RESUME.getNode(), SCREEN_RESUME.getNode());

        // 简历筛选 → 通过进入评分路由 / 拒绝进入发送拒绝
        mainGraph.addConditionalEdges(SCREEN_RESUME.getNode(),
                edge_async(state -> {
                    String screeningDecision = state.value("screening_decision")
                            .map(Object::toString).orElse(REJECT.getCode());
                    return screeningDecision;
                }),
                Map.of(
                        PASS.getCode(), "scorer_router_node",
                        REJECT.getCode(), SEND_REJECTION.getNode()
                )
        );

        // 评分路由：根据目标岗位选择 Java/前端/算法 之一
        mainGraph.addConditionalEdges("scorer_router_node",
                edge_async(state -> {
                    String targetPosition = state.value("targetPosition")
                            .map(Object::toString).orElse("").toLowerCase();
                    if (targetPosition.contains("java") || targetPosition.contains("后端")) {
                        return "java";
                    } else if (targetPosition.contains("前端") || targetPosition.contains("vue")
                            || targetPosition.contains("react") || targetPosition.contains("js")) {
                        return "front";
                    } else if (targetPosition.contains("算法") || targetPosition.contains("ai")
                            || targetPosition.contains("推荐") || targetPosition.contains("算法工程师")) {
                        return "algorithm";
                    }
                    return "java";
                }),
                Map.of(
                        "java", JAVA_SCORER.getNode(),
                        "front", FRONTEND_SCORER.getNode(),
                        "algorithm", ALGORITHM_SCORER.getNode()
                )
        );

        // 岗位评分（java/前端/算法三选一）→ 经验+文化（并行）
        mainGraph.addEdge(JAVA_SCORER.getNode(), EXPERIENCE_SCORER.getNode());
        mainGraph.addEdge(JAVA_SCORER.getNode(), CULTURE_SCORER.getNode());
        mainGraph.addEdge(FRONTEND_SCORER.getNode(), EXPERIENCE_SCORER.getNode());
        mainGraph.addEdge(FRONTEND_SCORER.getNode(), CULTURE_SCORER.getNode());
        mainGraph.addEdge(ALGORITHM_SCORER.getNode(), EXPERIENCE_SCORER.getNode());
        mainGraph.addEdge(ALGORITHM_SCORER.getNode(), CULTURE_SCORER.getNode());

        // 经验+文化 → 总评分
        mainGraph.addEdge(EXPERIENCE_SCORER.getNode(), SCORE_AGGREGATOR.getNode());
        mainGraph.addEdge(CULTURE_SCORER.getNode(), SCORE_AGGREGATOR.getNode());

        // 总评分 → 评分审批 HITL
        mainGraph.addEdge(SCORE_AGGREGATOR.getNode(), SCORE_APPROVAL.getNode());

        // 评分审批 → 通过进入笔试 / 拒绝进入拒绝 / 跳过直达一面
        // ScoreApprovalHitlNode 读取并输出 approve_result，条件边需与之对齐
        mainGraph.addConditionalEdges(SCORE_APPROVAL.getNode(),
                edge_async(state -> {
                    String approveResult = state.value("approve_result")
                            .map(Object::toString).orElse(REJECT.getCode());
                    return approveResult;
                }),
                Map.of(
                        PASS.getCode(), GEN_QUESTIONS.getNode(),
                        REJECT.getCode(), SEND_REJECTION.getNode(),
                        SKIP.getCode(), FIRST_INTERVIEW.getNode()
                )
        );

        // 笔试流程：出题 → 发题 → 候选人提交 → 答案评分
        mainGraph.addEdge(GEN_QUESTIONS.getNode(), SEND_QUESTIONS.getNode());
        mainGraph.addEdge(SEND_QUESTIONS.getNode(), CANDIDATE_SUBMIT.getNode());
        mainGraph.addEdge(CANDIDATE_SUBMIT.getNode(), ANSWER_SCORE.getNode());

        // 笔试评分 → 通过进入一面 / 失败进入拒绝
        mainGraph.addConditionalEdges(ANSWER_SCORE.getNode(),
                edge_async(state -> state.value("score_pass")
                        .map(Object::toString).orElse("fail")),
                Map.of(
                        "pass", FIRST_INTERVIEW.getNode(),
                        "fail", SEND_REJECTION.getNode()
                )
        );

        // 一面 HITL → 通过进入二面 / 拒绝进入拒绝
        mainGraph.addConditionalEdges(FIRST_INTERVIEW.getNode(),
                edge_async(state -> state.value("first_decision")
                        .map(Object::toString).orElse(REJECT.getCode())),
                Map.of(
                        "pass", SECOND_INTERVIEW.getNode(),
                        "reject", SEND_REJECTION.getNode()
                )
        );

        // 二面 HITL → 通过进入 HR 面 / 拒绝进入拒绝
        mainGraph.addConditionalEdges(SECOND_INTERVIEW.getNode(),
                edge_async(state -> state.value("second_decision")
                        .map(Object::toString).orElse(REJECT.getCode())),
                Map.of(
                        "pass", HR_INTERVIEW.getNode(),
                        "reject", SEND_REJECTION.getNode()
                )
        );

        // HR 面 HITL → 通过进入背调 / 拒绝进入拒绝
        mainGraph.addConditionalEdges(HR_INTERVIEW.getNode(),
                edge_async(state -> state.value("hr_decision")
                        .map(Object::toString).orElse(REJECT.getCode())),
                Map.of(
                        "pass", BACKGROUND_DECISION.getNode(),
                        "reject", SEND_REJECTION.getNode()
                )
        );

        // 背调 HITL → 通过生成 Offer / 拒绝进入拒绝
        mainGraph.addConditionalEdges(BACKGROUND_DECISION.getNode(),
                edge_async(state -> state.value("bg_decision")
                        .map(Object::toString).orElse(REJECT.getCode())),
                Map.of(
                        "pass", OFFER_GENERATOR.getNode(),
                        "reject", SEND_REJECTION.getNode()
                )
        );

        // Offer 生成 → Offer 审批 HITL
        mainGraph.addEdge(OFFER_GENERATOR.getNode(), OFFER_APPROVAL.getNode());

        // Offer 审批 HITL → 通过发送 Offer / 拒绝进入拒绝
        mainGraph.addConditionalEdges(OFFER_APPROVAL.getNode(),
                edge_async(state -> state.value("offer_approved")
                        .map(v -> Boolean.parseBoolean(v.toString())).orElse(false)
                        ? "pass" : "reject"),
                Map.of(
                        "pass", SEND_OFFER.getNode(),
                        "reject", SEND_REJECTION.getNode()
                )
        );

        // 发送 Offer → 结束
        mainGraph.addEdge(SEND_OFFER.getNode(), StateGraph.END);
        // 发送拒绝 → 结束
        mainGraph.addEdge(SEND_REJECTION.getNode(), StateGraph.END);

        return mainGraph;
    }

    private void printArchitecture(CompiledGraph mainGraph) {
        log.info("\n==================== MERMAID 流程图 ====================");
        GraphRepresentation mermaid = mainGraph.getGraph(GraphRepresentation.Type.MERMAID);
        log.info(mermaid.content());
        log.info("=========================================================\n");
    }
}
