package com.agent.core.multiagent;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.LlmRoutingAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.ParallelAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.SequentialAgent;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * 混合多智能体编排配置。
 *
 * <p>将三种编排模式组合为顺序工作流：
 * <ol>
 *   <li>{@link ParallelAgent}：并行收集旅游景点信息</li>
 *   <li>{@link LlmRoutingAgent}：基于 LLM 路由选择出游行程方案</li>
 *   <li>{@link ReactAgent}：分析预算数据</li>
 * </ol>
 *
 * @Author LiYuanYuan
 * @Version 1.1
 */
@Configuration
public class MixtureMutiAgent {

    private final DashScopeChatModel chatModel;

    /** 旅游景点分析 Agent（并行执行） */
    private final ParallelAgent parallelAgent;

    /** 出游行程规划 Agent（LLM 路由选择） */
    private final LlmRoutingAgent tourItineraryAgent;

    public MixtureMutiAgent(DashScopeChatModel chatModel,
                            @Qualifier("parallel_agent") ParallelAgent parallelAgent,
                            @Qualifier("tourItineraryAgent") LlmRoutingAgent tourItineraryAgent
    ) {
        this.chatModel = chatModel;
        this.parallelAgent = parallelAgent;
        this.tourItineraryAgent = tourItineraryAgent;
    }

    @Bean("mixture_agent")
    public SequentialAgent mixtureAgent() {

        // 1. 预算分析 Agent（ReactAgent，依赖前序步骤产出的 parallel_result）
        ReactAgent budgetAnalysis = ReactAgent.builder()
                .name("budget_analysis_agent")
                .model(chatModel)
                .description("分析预算数据")
                .instruction("请基于以下收集到的旅游信息（天气、酒店、景区）进行预算分析并提供见解：{parallel_result}")
                .outputKey("budget_analysis_result")
                .build();

        // 2. 组合成顺序工作流：并行收集景点信息 -> 路由选择出游行程 -> 分析预算数据
        //    直接复用注入的 parallelAgent 和 tourItineraryAgent，无需额外的局部变量包装
        return SequentialAgent.builder()
                .name("mixture_workflow")
                .description("混合工作流：并行收集景点信息 -> 路由选择出游行程 -> 分析预算数据")
                .subAgents(List.of(parallelAgent, tourItineraryAgent, budgetAnalysis))
                .build();
    }

}
