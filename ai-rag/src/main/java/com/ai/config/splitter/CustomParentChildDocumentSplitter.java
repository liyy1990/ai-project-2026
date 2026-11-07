package com.ai.config.splitter;

import org.springframework.ai.document.Document;
import org.springframework.ai.document.DocumentTransformer;

import java.util.*;

/**
 * @Author LiYuanYuan
 * @Description: 自定义 父子分档 分割
 * @Version 1.0
 */
public class CustomParentChildDocumentSplitter implements DocumentTransformer {

    private final DocumentTransformer parentSplitter; // 父块切分器（如按段落/标题）
    private final DocumentTransformer childSplitter;  // 子块切分器（如按句子/字符）
    private final int minChildLength;                 // 子块最小长度过滤

    public CustomParentChildDocumentSplitter(DocumentTransformer parentSplitter,
                                             DocumentTransformer childSplitter,
                                             int minChildLength) {
        this.parentSplitter = parentSplitter;
        this.childSplitter = childSplitter;
        this.minChildLength = minChildLength;
    }

    @Override
    public List<Document> apply(List<Document> documents) {
        List<Document> allChunks = new ArrayList<>();
        
        for (Document originalDoc : documents) {
            // 1. 生成父块 (Parent Chunks)
            List<Document> parentChunks = parentSplitter.apply(List.of(originalDoc));
            
            for (Document parentChunk : parentChunks) {
                // 将父块加入结果集，并标记类型
                parentChunk.getMetadata().put("chunk_type", "parent");
                parentChunk.getMetadata().put("parent_id", parentChunk.getId());
                allChunks.add(parentChunk);

                // 2. 基于父块生成子块 (Child Chunks)
                List<Document> childChunks = childSplitter.apply(List.of(parentChunk));
                
                for (Document childChunk : childChunks) {
                    // 过滤过短的 无意义短句（如标点残留）
                    if (childChunk.getText().trim().length() < minChildLength) {
                        continue;
                    }
                    // 绑定父子关系，并将子块加入结果集
                    childChunk.getMetadata().put("chunk_type", "child");
                    childChunk.getMetadata().put("parent_id", parentChunk.getId());
                    allChunks.add(childChunk);
                }
            }
        }
        return allChunks;
    }
}