package com.finance.llm;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 多 API Key 轮询的 ChatModel。
 * 每个请求按轮询选一个 Key，把并发分摊到多个 Key 上；单个 Key 触发限流/欠费时自动切换到下一个。
 */
@Slf4j
public class MultiKeyChatModel implements ChatModel {

    private final List<ChatModel> delegates;

    private final ChatOptions defaultOptions;

    private final AtomicInteger cursor = new AtomicInteger();

    public MultiKeyChatModel(List<ChatModel> delegates, ChatOptions defaultOptions) {
        if (delegates == null || delegates.isEmpty()) {
            throw new IllegalStateException("未配置任何 DashScope API Key，无法初始化 ChatModel");
        }
        this.delegates = delegates;
        this.defaultOptions = defaultOptions;
    }

    @Override
    public ChatResponse call(Prompt prompt) {
        int start = nextIndex();
        RuntimeException last = null;
        for (int i = 0; i < delegates.size(); i++) {
            int index = (start + i) % delegates.size();
            try {
                return delegates.get(index).call(prompt);
            } catch (RuntimeException e) {
                last = e;
                log.warn("[多Key] 第 {} 个 Key 调用失败，切换下一个：{}", index + 1, e.getMessage());
            }
        }
        throw last;
    }

    @Override
    public Flux<ChatResponse> stream(Prompt prompt) {
        return streamFrom(prompt, nextIndex(), 0);
    }

    /**
     * 流式调用失败时切换到下一个 Key；一旦已经输出过内容就不再重试，避免答案重复
     */
    private Flux<ChatResponse> streamFrom(Prompt prompt, int index, int tried) {
        if (tried >= delegates.size()) {
            return Flux.error(new IllegalStateException("所有 DashScope API Key 均不可用"));
        }
        AtomicBoolean emitted = new AtomicBoolean(false);
        Flux<ChatResponse> flux;
        try {
            flux = delegates.get(index).stream(prompt);
        } catch (RuntimeException e) {
            // 部分实现会在返回 Flux 之前同步抛错（如 429 在重试耗尽后直接抛出），这里必须同步切换
            log.warn("[多Key] 第 {} 个 Key 流式调用失败，切换下一个：{}", index + 1, e.getMessage());
            return streamFrom(prompt, (index + 1) % delegates.size(), tried + 1);
        }
        return flux
                .doOnNext(response -> emitted.set(true))
                .onErrorResume(e -> {
                    if (emitted.get()) {
                        return Flux.error(e);
                    }
                    log.warn("[多Key] 第 {} 个 Key 流式调用失败，切换下一个：{}", index + 1, e.getMessage());
                    return streamFrom(prompt, (index + 1) % delegates.size(), tried + 1);
                });
    }

    private int nextIndex() {
        return Math.floorMod(cursor.getAndIncrement(), delegates.size());
    }

    @Override
    public ChatOptions getDefaultOptions() {
        return defaultOptions;
    }

    /**
     * 已参与轮询的 Key 数量，便于监控
     */
    public int keyCount() {
        return delegates.size();
    }
}
