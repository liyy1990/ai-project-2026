package com.finance.core.graph;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;

import java.util.Map;

/**
 * 预路由工作流 - LLM 节点：头寸校验。
 * 基于资金计划结果，校验资金头寸是否充足，给出校验结论。
 */
@Slf4j
public class PositionCheckNode implements NodeAction {

    private static final String PROMPT = """
            你是头寸校验助手。请对以下资金计划进行头寸校验，
            判断当日可用头寸能否覆盖计划放款金额，并给出校验结论（通过/不通过）及原因。
            资金计划：%s
            """;

    private final ChatModel chatModel;

    public PositionCheckNode(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) throws Exception {
        String fundPlan = state.value("fund_plan_result").map(Object::toString)
                .orElseThrow(() -> new IllegalStateException("资金计划不存在，请先执行 fund_plan 节点"));
        String reply = chatModel.call(PROMPT.formatted(fundPlan));
        log.info("[节点: position_check] 头寸校验完成，长度={}", reply.length());
        return Map.of(
                "current_step", "position_check_done",
                "position_check_result", reply,
                "messages", reply
        );
    }
}
