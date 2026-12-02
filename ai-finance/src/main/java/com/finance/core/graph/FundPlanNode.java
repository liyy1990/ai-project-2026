package com.finance.core.graph;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;

import java.util.Map;

/**
 * 预路由工作流 - LLM 节点：资金计划。
 * 根据用户输入生成初步资金计划建议。
 */
@Slf4j
public class FundPlanNode implements NodeAction {

    private static final String PROMPT = """
            你是资金计划助手。请根据以下业务诉求，给出资金计划建议，
            内容包括：建议资金来源类型（自营/联贷/增信）、计划放款金额、计划放款时间。
            用户输入：%s
            """;

    private final ChatModel chatModel;

    public FundPlanNode(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String input = state.value("input").map(Object::toString)
                .orElseThrow(() -> new IllegalStateException("缺少输入参数 input"));
        String reply = chatModel.call(PROMPT.formatted(input));
        log.info("[节点: fund_plan] 资金计划生成完成，长度={}", reply.length());
        return Map.of(
                "current_step", "fund_plan_done",
                "fund_plan_result", reply,
                "messages", reply
        );
    }
}
