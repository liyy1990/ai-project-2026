package com.ai.controller.rag;

import com.ai.advisors.MetadataAwareQuestionAnswerAdvisor;
import com.ai.aspect.LoggerRecord;
import com.ai.aspect.interceptor.jwt.BaseContext;
import com.ai.constant.ApplicationConstant;
import com.ai.entity.SensitiveWords;
import com.ai.enums.RagPromptEnums;
import com.ai.enums.RedisKeyEnum;
import com.ai.service.HotWordService;
import com.ai.service.RedisService;
import com.ai.service.SensitiveWordsService;
import com.alibaba.cloud.ai.dashscope.rerank.DashScopeRerankModel;
import com.alibaba.fastjson.JSON;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.PromptChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.client.advisor.vectorstore.QuestionAnswerAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.milvus.MilvusSearchRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Slf4j
@RestController
@RequestMapping(ApplicationConstant.API_VERSION + "/aiRag")
@Tag(name = "AIRagController", description = "RAG会话接口")
public class AIRagController {
    ChatClient chatClient; // 聊天客户端
    VectorStore vectorStore; // 向量存储
    ChatModel charModel; // 模型

    @Autowired
    private RedisService redisService;
    @Autowired
    private DashScopeRerankModel dashScopeRerankModel; // 重排模型

    @Autowired
    private SensitiveWordsService sensitiveWordsService; // 敏感词

    @Autowired
    private HotWordService hotWordService; // 热门词

    // 向量检索召回条数
    private static final int RECALL_TOP_K = 12;
    // IVF_FLAT 检索扫描的簇数量，默认 1 会严重漏召回
    private static final int MILVUS_NPROBE = 32;

    public static final String DEFAULT_SYSTEM_PROMPT = """
            你是一个AI智能助手，你的任务是根据用户的问题，从数据库中检索相关的信息。
            用户问题：{user_question}
            当前时间：{current_time}
            """;

    private ChatMemory chatMemory;
//    @Autowired
//    private RagTool ragTool;

    public AIRagController(ChatClient chatClient, VectorStore vectorStore, ChatModel charModel, ChatMemory chatMemory) {
        this.vectorStore = vectorStore;
        this.charModel = charModel;
        this.chatClient = ChatClient.builder(charModel)
                .defaultSystem(DEFAULT_SYSTEM_PROMPT)
                .defaultSystem(p -> p.param("user_question", ""))
                .defaultAdvisors(
                        PromptChatMemoryAdvisor.builder(chatMemory).build(), // 聊天记忆
                        SimpleLoggerAdvisor.builder().build(), // 日志
                        new MetadataAwareQuestionAnswerAdvisor() // 元数据感知问答
                )
//                .defaultTools(ragTool)
                .build();
        this.chatMemory = chatMemory;
    }

    /**
     * RAG会话
     * @param sources 数据源
     * @param message 用户问题
     * @param topic 用户问题主题
     * @return RAG查询结果
     */
    @LoggerRecord
    @PostMapping(value = "/ragSession")
    @Operation(summary = "RAG会话", description = "")
    public Flux<String> ragSession(@RequestParam(value = "sources", required = false) List<String> sources,
                                   @RequestParam(value = "message", defaultValue = "你好") String message,
                                   @RequestParam(value = "topic", required = false) String topic) throws Exception {
        // 敏感词过滤
        List<SensitiveWords> sensitiveWords = sensitiveWordsService.list();

        for (SensitiveWords sensitiveWord : sensitiveWords) {
            if (message.contains(sensitiveWord.getWord())) {
                return Flux.just("包含敏感词：" + sensitiveWord.getWord());
            }
        }
        // 热门词实时统计（异步不阻塞主流程）
        hotWordService.accumulate(message, "RAG");
        return dealNormalRagQuery(sources, message, topic);
    }

    /**
     * 检索知识库片段
     * IVF_FLAT 索引默认 nprobe=1，只扫描一个簇，容易漏召回；这里显式指定 nprobe 提升召回
     */
    private List<Document> retrieve(String message, List<String> sources) {
        MilvusSearchRequest searchRequest = MilvusSearchRequest.milvusBuilder()
                .query(message)
                .similarityThreshold(0.1)
                .topK(RECALL_TOP_K)
                .filterExpression("source in " + JSON.toJSONString(sources))
                .searchParamsJson("{\"nprobe\": " + MILVUS_NPROBE + "}")
                .build();
        List<Document> documents = vectorStore.similaritySearch(searchRequest);
        if (CollectionUtils.isEmpty(documents)) {
            return Collections.emptyList();
        }
        log.info("RAG 检索：topK={} nprobe={} 召回 {} 条", RECALL_TOP_K, MILVUS_NPROBE, documents.size());
        return documents;
    }

    /**
     * 处理普通RAG查询
     * @param sources 数据源
     * @param message 用户问题
     * @return RAG查询结果
     */
    private Flux<String> dealNormalRagQuery(List<String> sources, String message, String topic) {
        // 构建会话ID
        String conversationId = topic + BaseContext.getCurrentUserName();
        String conversationIdListStr = redisService.get(RedisKeyEnum.RAG_TOPIC_CACHE.getKey(), String.class);
        List<String> conversationIdList = new ArrayList<>();
        if (!StringUtils.isEmpty(conversationIdListStr)) {
            conversationIdList = JSON.parseArray(conversationIdListStr, String.class);
            if (!conversationIdList.contains(conversationId)) {
                conversationIdList.add(conversationId);
            }
        } else {
            conversationIdList.add(conversationId);
        }

        redisService.set(RedisKeyEnum.RAG_TOPIC_CACHE, JSON.toJSONString(conversationIdList));
        // 构建请求规范
        ChatClient.ChatClientRequestSpec requestSpec = chatClient.prompt()
                .user(message)
                .system(sys -> sys.param("current_time", LocalDate.now().toString()))
                .advisors(a -> a.param("userMessage", message))
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, topic + BaseContext.getCurrentUserName()));
        if (!CollectionUtils.isEmpty(sources)) {
            List<Document> documents = retrieve(message, sources);
            requestSpec = requestSpec
                    .system(a -> a.param("user_question", RagPromptEnums.rag_session_prompt.getPrompt()))
                    // 将检索到的文档放入上下文，由 MetadataAwareQuestionAnswerAdvisor 拼装
                    .advisors(a -> a.param(QuestionAnswerAdvisor.RETRIEVED_DOCUMENTS, documents));
        }
        Flux<String> content = requestSpec.stream().content();
        return content;
    }
    private void vectorStoreInfo(String message, List<String> sources) {
        SearchRequest searchRequest = SearchRequest.builder()
                .query(message)
                .similarityThreshold(0.1).topK(5)
                .filterExpression("source in " + JSON.toJSONString(sources))
                .build();

        List<Document> documents = vectorStore.similaritySearch(searchRequest);
        for (Document document : documents) {

            //
            String text = document.getText();
            //数据所属文件
            String source = document.getMetadata().get("source").toString();
        }

    }


    @LoggerRecord
    @PostMapping(value = "/ragTopics")
    @Operation(summary = "RAG主题", description = "")
    public List<String> ragTopics() {
        String conversationIdListStr = redisService.get(RedisKeyEnum.RAG_TOPIC_CACHE.getKey(),String.class);
        if (StringUtils.isEmpty(conversationIdListStr)) {
            return Collections.emptyList();
        }
        return JSON.parseArray(conversationIdListStr, String.class);
    }

    @LoggerRecord
    @PostMapping(value = "/delRagTopic")
    @Operation(summary = "删除RAG主题", description = "")
    public List<String> delRagTopic(@RequestParam(value = "topic", required = true) String topic) {
        String conversationId = topic + BaseContext.getCurrentUserName();
        String conversationIdListStr = redisService.get(RedisKeyEnum.RAG_TOPIC_CACHE.getKey(),String.class);
        if (!StringUtils.isEmpty(conversationIdListStr)) {
            List<String> conversationIdList = JSON.parseArray(conversationIdListStr, String.class);
            if (conversationIdList.contains(conversationId)) {
                conversationIdList.remove(conversationId);
            }
            redisService.set(RedisKeyEnum.RAG_TOPIC_CACHE, JSON.toJSONString(conversationIdList));
        }
        return JSON.parseArray(conversationIdListStr, String.class);
    }


    /**
     * 获取指定会话的所有历史消息
     * @param conversationId
     * @return
     */
    @LoggerRecord
    @PostMapping(value = "/getChatHistory")
    @Operation(summary = "历史会话", description = "")
    public List<Message> getChatHistory( @RequestParam(value = "conversationId") String conversationId) {
        // 获取指定会话的所有历史消息
        return chatMemory.get(conversationId);
    }



}
