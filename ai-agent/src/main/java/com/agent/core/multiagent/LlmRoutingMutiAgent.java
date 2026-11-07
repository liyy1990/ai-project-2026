package com.agent.core.multiagent;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.LlmRoutingAgent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 出游行程规划Agent
 * @Version 1.0
 */
@Slf4j
@Configuration
public class LlmRoutingMutiAgent {
    private final DashScopeChatModel chatModel;

    public LlmRoutingMutiAgent(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Bean("tourItineraryAgent")
    public LlmRoutingAgent tourItineraryAgent() {
        // 创建专业化的子Agent
        ReactAgent routeAnalysis = ReactAgent.builder()
                .name("route_analysis_agent")
                .model(chatModel)
                .description("自驾路线分析")
                .instruction("""
                      请根据以下研究结果生成一份自驾路线分析。
                      研究结果：{parallel_result}
                      """)
                .outputKey("route_analysis")
                .build();

        ReactAgent trainRouteAnalysis = ReactAgent.builder()
                .name("train_route_analysis_agent")
                .model(chatModel)
                .description("火车路线分析报告")
                .instruction("""
                      请根据以下研究结果生成一份火车路线分析报告。

                      研究结果：{parallel_result}
                      """)
                .outputKey("train_route_analysis")
                .build();

        ReactAgent planeRouteAnalysis = ReactAgent.builder()
                .name("plane_route_analysis_agent")
                .model(chatModel)
                .description("飞机路线分析报告")
                .instruction("""
                      请根据以下研究结果生成一份飞机路线分析报告。

                      研究结果：{parallel_result}
                      """)
                .outputKey("plane_route_analysis")
                .build();

        // 创建路由Agent
        LlmRoutingAgent routingAgent = LlmRoutingAgent.builder()
                .name("content_routing_agent")
                .description("根据用户需求智能路由到合适的专家Agent")
                .systemPrompt("""
                        请仔细分析用户输入，根据以下规则选择最合适的Agent：
                        1. 自驾路线分析 -> route_analysis_agent
                        2. 火车路线分析 -> train_route_analysis_agent
                        3. 飞机路线分析 -> plane_route_analysis_agent
                        """)
                .model(chatModel)
                .subAgents(List.of(routeAnalysis, trainRouteAnalysis, planeRouteAnalysis))
                .build();
        return routingAgent;
    }

}

