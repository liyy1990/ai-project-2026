package com.finance.controller.rag;

import com.finance.aspect.FinanceLoggerRecord;
import com.finance.service.upstream.AiRagUpstreamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 金融 RAG 对话接口（向量检索 + Rerank + SSE 流式输出）
 */
@Slf4j
@RestController
@RequestMapping("/finance/v1/rag")
@Tag(name = "FinanceRagController", description = "金融知识库 RAG 对话")
public class FinanceRagController {

    private static final String SYSTEM_PROMPT_TEMPLATE =
            """
            你是金融知识库 AI 助手。请严格基于以下参考资料回答用户问题；
            若参考资料不足以支撑结论，请明确告知用户"根据当前知识库无法确定"，不要自行编造。
            回答末尾以"📚 参考：[来源列表]"的形式列出溯源来源（文件名 + 分类）。
            
            参考资料：
            {context}
            """;

    @Autowired
    private ChatClient.Builder chatClientBuilder;

    @Autowired
    private VectorStore vectorStore;

    @Autowired
    private AiRagUpstreamService aiRagUpstreamService;

    @Operation(summary = "RAG 对话", description = "基于金融知识库的 RAG 问答，SSE 流式返回")
    @PostMapping(value = "/ragSession", produces = "text/event-stream;charset=UTF-8")
    @FinanceLoggerRecord(action = "RAG 对话", agentName = "FinanceRagAgent")
    public Flux<String> ragSession(
            @RequestParam("message") String message,
            @RequestParam(value = "conversationId", required = false) String conversationId) {

        log.info("[ai-finance][RAG] message={}, conversationId={}", message, conversationId);

        // 1) 敏感词检测
        List<String> hitWords = aiRagUpstreamService.checkSensitiveWords(message);
        if (!hitWords.isEmpty()) {
            String hitMsg = "包含敏感词：" + String.join(", ", hitWords);
            log.warn("[ai-finance][RAG] 命中敏感词: {}", hitWords);
            return Flux.just(hitMsg);
        }

        // 2) 向量检索（MVP 纯向量检索，Rerank 留 TODO 后续接入 BM25+RRF 混合检索时一起上）
        List<Document> topDocs;
        try {
            topDocs = vectorStore.similaritySearch(
                    SearchRequest.builder()
                            .query(message)
                            .topK(5)
                            .similarityThreshold(0.1f)
                            .build());
        } catch (Exception e) {
            log.error("[ai-finance][RAG] 向量检索失败", e);
            return Flux.just("系统繁忙，知识库检索失败，请稍后重试。");
        }

        List<Document> reranked = topDocs;

        if (reranked.isEmpty()) {
            return Flux.just("抱歉，当前知识库中没有找到与您问题相关的金融资料。");
        }

        // 4) 组装 sources 引用
        String context = reranked.stream()
                .map(d -> "- [" + d.getMetadata().getOrDefault("fileName", "unknown")
                        + "/" + d.getMetadata().getOrDefault("category", "") + "] " + d.getText())
                .collect(Collectors.joining("\n"));

        String sources = reranked.stream()
                .map(d -> (String) d.getMetadata().getOrDefault("fileName", "unknown"))
                .distinct()
                .collect(Collectors.joining(", "));

        // 5) ChatClient 流式生成
        ChatClient chatClient = chatClientBuilder.build();
        return chatClient.prompt()
                .system(spec -> spec.text(SYSTEM_PROMPT_TEMPLATE).param("context", context))
                .user(message)
                .advisors(SimpleLoggerAdvisor.builder().build())
                .stream()
                .content()
                .doOnComplete(() -> log.info("[ai-finance][RAG] 对话完成，sources={}", sources))
                .onErrorResume(e -> {
                    log.error("[ai-finance][RAG] 生成失败", e);
                    return Flux.just("生成失败：" + e.getMessage());
                });
    }
}
