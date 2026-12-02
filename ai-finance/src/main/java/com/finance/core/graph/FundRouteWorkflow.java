package com.finance.core.graph;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.CompileConfig;
import com.alibaba.cloud.ai.graph.KeyStrategyFactory;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.alibaba.cloud.ai.graph.state.strategy.AppendStrategy;
import com.alibaba.cloud.ai.graph.state.strategy.ReplaceStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Map;

import static com.alibaba.cloud.ai.graph.action.AsyncNodeAction.node_async;

/**
 * 预路由工作流：START -> 资金计划 -> 头寸校验 -> END。
 * State：messages（追加）、current_step / input / 各节点结果（覆盖）。
 */
@Slf4j
@Configuration
public class FundRouteWorkflow {

    @Bean("fundRouteGraph")
    public CompiledGraph buildFundRouteGraph(ChatModel chatModel) throws GraphStateException {
        KeyStrategyFactory keyStrategy = () -> Map.ofEntries(
                Map.entry("input", new ReplaceStrategy()),
                Map.entry("current_step", new ReplaceStrategy()),
                Map.entry("fund_plan_result", new ReplaceStrategy()),
                Map.entry("position_check_result", new ReplaceStrategy()),
                Map.entry("messages", new AppendStrategy())
        );

        StateGraph graph = new StateGraph("fund_route", keyStrategy)
                .addNode("fund_plan", node_async(new FundPlanNode(chatModel)))
                .addNode("position_check", node_async(new PositionCheckNode(chatModel)))
                .addEdge(StateGraph.START, "fund_plan")
                .addEdge("fund_plan", "position_check")
                .addEdge("position_check", StateGraph.END);

        CompiledGraph compiled = graph.compile(CompileConfig.builder().recursionLimit(10).build());
        log.info("预路由工作流构建完成：START -> fund_plan -> position_check -> END");
        return compiled;
    }
}
