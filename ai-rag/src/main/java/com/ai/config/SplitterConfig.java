package com.ai.config;

import com.ai.config.splitter.CustomParentChildDocumentSplitter;
import com.ai.config.splitter.CustomRecursiveTextSplitter;
//import com.ai.config.splitter.CustomDialogueTurnSplitter;
import com.alibaba.cloud.ai.transformer.splitter.SentenceSplitter;
import org.springframework.ai.document.DocumentTransformer;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

/**
 * @Author LiYuanYuan
 * @Description: 分块策略配置类
 * @Version 1.0
 */
@Configuration
public class SplitterConfig {
    /**
     * 固定大小分块 (Spring AI)
     * 适用场景：对精度要求不高、格式极其规范的短文本；
     * 调优说明：chunkSize=500, overlap=50 (10%重叠)，适合 FAQ 和短文本
     */
    @Bean("fixedSizeSplitter")
    public TokenTextSplitter fixedSizeSplitter() {
        return TokenTextSplitter.builder()
                .withChunkSize(500)           // 目标 Token 数
                .withMinChunkSizeChars(100)   // 最小字符数，防止切得太碎
                .withMinChunkLengthToEmbed(10)// 最小向量化长度，过滤无意义标点
                .withMaxNumChunks(1000)       // 单文档最大分块数，防止内存溢出
                .withKeepSeparator(true)      // 保留换行符，维持段落格式
                .build();
    }
    /**
     * 递归字符分块 (自定义) - 推荐作为默认首选
     * 适用场景：通用文档、博客、新闻、长篇技术文档、企业报告等。
     * 调优说明：chunkSize=1000, overlap=200 (20%重叠)，适合通用长文档
     * @return
     */
    @Primary // 标记为默认首选，注入时如果不加 @Qualifier 默认用这个
    @Bean("customRecursiveTextSplitter")
    public CustomRecursiveTextSplitter recursiveSplitter() {
        return new CustomRecursiveTextSplitter(1024, 200, null);
    }

    /**
     * 文档结构感知分块 (Spring AI)
     * 适用场景：结构化极强的文档，如规章制度、产品手册、API 接口文档、技术白皮书、法律法规等。
     * 调优说明：chunkSize=1000，保留标题层级，适合 Markdown/Word 手册
     * @return
     */
    @Bean("structureAwareSplitter")
    public TokenTextSplitter structureAwareSplitter() {
        return TokenTextSplitter.builder()
                .withChunkSize(1000)
                .withMinChunkSizeChars(200)
                .withKeepSeparator(true)
                .build();
    }

    /**
     * 层次化分块 / 父子索引 (LangChain4j)
     * 适用场景：企业级复杂知识库、超长文档、多模态混合文档
     * 调优说明：chunkSize=200, overlap=20，细粒度，专门用于存入 Milvus 向量库
     * @return
     */
    @Bean("parentChildSplitter")
    public DocumentTransformer parentChildSplitter() {
        // 父块切分器：按段落/标题切分，例如 1024 tokens
        DocumentTransformer parentSplitter = new TokenTextSplitter(1024, 400, 5, 5000, true);

        // 子块切分器：Spring AI Alibaba 提供的中文句子切分器，256 tokens
        DocumentTransformer childSplitter = new SentenceSplitter(256);

        // 组装父子分割器，过滤掉小于 10 个字符的子块
        return new CustomParentChildDocumentSplitter(parentSplitter, childSplitter, 10);
    }

    /**
     * 对话轮次分块 (LangChain4j)
     * 适用场景：客服对话记录、用户访谈、聊天记录、邮件往来等非结构化流式文本。
     */
//    @Bean("dialogueSplitter")
//    public CustomDialogueTurnSplitter dialogueSplitter() {
//        return new CustomDialogueTurnSplitter(4); // 窗口大小设为 4 轮
//    }


}
