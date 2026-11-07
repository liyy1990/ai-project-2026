package com.agent.config;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.agent.flow.agent.ParallelAgent;
import org.springframework.ai.chat.messages.Message;

import java.util.Map;

/**
 * 自定义合并策略。
 *
 * <p>合并所有 Agent 的输出，将结果存储在 "all_results" 键中，
 * 每个 Agent 的输出之间用 "---" 分隔。
 *
 * @Author LiYuanYuan
 * @Version 1.1
 */
public class CustomMergeStrategy implements ParallelAgent.MergeStrategy {
    @Override
    public Object merge(Map<String, Object> mergeResult, OverAllState state) {
        // 从每个Agent的状态中提取输出
        state.data().forEach((key, value) -> {
            if (key.endsWith("_result")) {
                Message message = (Message) value;
                mergeResult.put(key, message.getText());
                Object existing = mergeResult.get("all_results");
                if (existing == null) {
                    mergeResult.put("all_results", message.getText());
                } else {
                    mergeResult.put("all_results", existing + "---" + message.getText());
                }
            }
        });
        return mergeResult;
    }

}