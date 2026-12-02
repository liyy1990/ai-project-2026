package com.finance.core.graph;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.OverAllState;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 预路由工作流单测：输入一段文本，验证 Agent 依次经过
 * 资金计划、头寸校验两个 LLM 节点并返回回复。
 */
class FundRouteWorkflowTest {

    @Test
    void shouldReturnLlmReplyForInputText() throws Exception {
        ChatModel stub = new ChatModel() {
            @Override
            public ChatResponse call(Prompt prompt) {
                return new ChatResponse(List.of(new Generation(new AssistantMessage("LLM回复:" + prompt.getContents()))));
            }

            @Override
            public Flux<ChatResponse> stream(Prompt prompt) {
                return Flux.empty();
            }
        };

        CompiledGraph graph = new FundRouteWorkflow().buildFundRouteGraph(stub);
        OverAllState result = graph.invoke(Map.of("input", "某借款项目计划明日放款500万元"))
                .orElseThrow(() -> new IllegalStateException("工作流未返回结果"));

        assertEquals("position_check_done", result.value("current_step").orElse(null));
        assertTrue(result.value("fund_plan_result").isPresent(), "资金计划节点应产出结果");
        assertTrue(result.value("position_check_result").isPresent(), "头寸校验节点应产出结果");
        List<?> messages = (List<?>) result.value("messages").orElse(List.of());
        assertEquals(2, messages.size(), "两个 LLM 节点各应追加一条回复");
    }
}
