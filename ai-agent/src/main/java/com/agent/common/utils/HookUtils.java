package com.agent.common.utils;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.agent.hook.summarization.SummarizationHook;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Slf4j
@Service
public class HookUtils {

    public SummarizationHook summarizationHook(DashScopeChatModel chatModel) {
        // 创建消息压缩 Hook
        SummarizationHook summarizationHook = SummarizationHook.builder()
                .model(chatModel)
                // 触发摘要之前的最大 token 数， 设置模型的最大 token 数
                .maxTokensBeforeSummary(1024)
                // 消息需要保留的条数
                .messagesToKeep(10)
                // 是否保留第一条消息
                .keepFirstUserMessage(true)
                .build();
        return summarizationHook;
    }


}
