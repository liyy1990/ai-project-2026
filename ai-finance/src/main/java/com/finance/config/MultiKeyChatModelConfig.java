package com.finance.config;

import com.alibaba.cloud.ai.autoconfigure.dashscope.DashScopeChatProperties;
import com.alibaba.cloud.ai.dashscope.api.DashScopeApi;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import com.finance.llm.MultiKeyChatModel;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 多 API Key 轮询配置。
 * 首个 Key 仍取 spring.ai.dashscope.api-key，其余 Key 取 ai.dashscope.api-keys（逗号分隔），
 * 通过 @Primary 替换自动配置的单个 ChatModel，实现并发分摊与故障切换。
 */
@Slf4j
@Configuration
public class MultiKeyChatModelConfig {

    @Value("${spring.ai.dashscope.api-key:}")
    private String primaryKey;

    @Value("${ai.dashscope.api-keys:}")
    private String extraKeys;

    @Bean
    @Primary
    public MultiKeyChatModel multiKeyChatModel(DashScopeChatProperties chatProperties) {
        List<String> keys = new ArrayList<>();
        if (StringUtils.hasText(primaryKey)) {
            keys.add(primaryKey.trim());
        }
        if (StringUtils.hasText(extraKeys)) {
            for (String key : extraKeys.split(",")) {
                if (StringUtils.hasText(key) && !keys.contains(key.trim())) {
                    keys.add(key.trim());
                }
            }
        }

        DashScopeChatOptions options = chatProperties.getOptions() != null
                ? chatProperties.getOptions() : DashScopeChatOptions.builder().build();

        List<ChatModel> delegates = new ArrayList<>(keys.size());
        for (String key : keys) {
            delegates.add(DashScopeChatModel.builder()
                    .dashScopeApi(DashScopeApi.builder().apiKey(key).build())
                    .defaultOptions(options)
                    .build());
        }
        log.info("[多Key] ChatModel 已启用 {} 个 DashScope Key 轮询", delegates.size());
        return new MultiKeyChatModel(delegates, options);
    }
}
