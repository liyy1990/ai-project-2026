package com.agent.infrastructure.aspect;

import com.agent.controller.token.properties.TokenPricingProperties;
import com.agent.controller.token.service.TokenUsageService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import reactor.core.publisher.Flux;

/**
 * @author Liyy
 * @date 2026/12/12
 * @version 1.0
 * @description Token 计量切面：拦截所有 ChatModel 的同步/流式调用，读取 usage 元数据后记账。
 * 采用 AOP 而非包装 Bean，目的是保留 DashScopeChatModel 原始 Bean 类型
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class TokenUsageAspect {

    private final TokenUsageService tokenUsageService;
    private final TokenPricingProperties pricingProperties;

    /** DashScope 响应的 metadata 不填充模型名，缺失时用配置的当前模型兜底，保证计价命中正确费率 */
    @Value("${spring.ai.dashscope.chat.options.model:qwen-max}")
    private String defaultModel;

    /**
     * 同步调用：在切面入口捕获请求上下文（流式后续回调已不在请求线程上）
     * @param pjp 切入点
     * @return 调用结果
     */
    @Around("execution(* org.springframework.ai.chat.model.ChatModel.call(org.springframework.ai.chat.prompt.Prompt))")
    public Object aroundCall(ProceedingJoinPoint pjp) throws Throwable {
        Attr attr = currentAttr();
        Object result = pjp.proceed();
        if (result instanceof ChatResponse response) {
            recordUsage(response, attr);
        }
        return result;
    }

    /**
     * 流式调用：仅在携带有效 usage 的分片上记账
     * @param pjp
     * @return
     * @throws Throwable
     */
    @Around("execution(* org.springframework.ai.chat.model.ChatModel.stream(org.springframework.ai.chat.prompt.Prompt))")
    public Object aroundStream(ProceedingJoinPoint pjp) throws Throwable {
        Attr attr = currentAttr();
        Object result = pjp.proceed();
        if (result instanceof Flux<?> flux) {
            return flux.doOnNext(o -> {
                if (o instanceof ChatResponse response) {
                    log.debug("[token] 流式调用响应: {}", response);
                    recordUsage(response, attr);
                }
            });
        }
        return result;
    }

    /**
     * 记录 Token 消耗：从 ChatResponse 中提取取 promptTokens 和 completionTokens，记录到 Redis
     * @param response 模型调用响应
     * @param attr 请求上下文属性
     */
    private void recordUsage(ChatResponse response, Attr attr) {
        if (!pricingProperties.isEnabled()) {
            log.info("[token] 计量开关已关闭，不记录 Token 消耗");
           return;
        }
        try {
            if (response == null || response.getMetadata() == null) {
                log.warn("[token] 模型调用响应为空，不记录 Token 消耗");
                return;
            }
            Usage usage = response.getMetadata().getUsage();
            if (usage == null) {
                log.warn("[token] 模型调用响应的 usage 为空，不记录 Token 消耗");
                return;
            }
            Integer prompt = usage.getPromptTokens();
            Integer completion = usage.getCompletionTokens();
            if ((prompt == null || prompt == 0) && (completion == null || completion == 0)) {
                log.warn("[token] 模型调用响应的 usage 中输入输出 tokens 均为 0，不记录 Token 消耗");
                return;
            }
            String model = response.getMetadata().getModel();
            if (model == null || model.isBlank()) {
                log.warn("[token] 模型调用响应的 model 为空，使用默认模型 {} 记录 Token 消耗", defaultModel);
                model = defaultModel;
            }
            int promptTokens = prompt == null ? 0 : prompt;
            int completionTokens = completion == null ? 0 : completion;
            log.info("[token] 模型调用消耗 scene={} threadId={} 模型={} 输入Tokens={} 输出Tokens={} 总Tokens={}",
                    attr.scene, attr.threadId, model, promptTokens, completionTokens, promptTokens + completionTokens);
            tokenUsageService.record(attr.scene, attr.threadId, model, promptTokens, completionTokens);
        } catch (Exception e) {
            log.warn("[token] 计量异常（已忽略）: {}", e.getMessage());
        }
    }

    /**
     * 从当前请求上下文获取场景和线程 ID
     * @return 请求上下文属性
     */
    private Attr currentAttr() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest req = attrs.getRequest();
            String scene = null==req.getRequestURI()?"unknown":req.getRequestURI().split("/")[3];
            String threadId = req.getParameter("threadId");
            if (threadId == null) {
                threadId = "unknown";
            }
            return new Attr(scene, threadId);
        }
        return new Attr("async", "unknown");
    }

    private record Attr(String scene, String threadId) {
    }
}
