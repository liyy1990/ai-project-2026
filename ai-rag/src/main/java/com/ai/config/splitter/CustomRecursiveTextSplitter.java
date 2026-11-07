package com.ai.config.splitter;

import org.springframework.ai.document.Document;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * @Author LiYuanYuan
 * @Description: 自定义递归文本分割
 * @Version 1.0
 */
public class CustomRecursiveTextSplitter {
    private final int chunkSize;
    private final int chunkOverlap;
    private final String[] separators;

    public CustomRecursiveTextSplitter(int chunkSize, int chunkOverlap, String[] separators) {
        if (chunkSize <= 0) {
            throw new IllegalArgumentException("Chunk size must be positive");
        }
        if (chunkOverlap < 0 || chunkOverlap >= chunkSize) {
            throw new IllegalArgumentException("Chunk overlap must be non-negative and less than chunk size");
        }
        this.chunkSize = chunkSize;
        this.chunkOverlap = chunkOverlap;
        // 默认中文分隔符
        this.separators = Objects.requireNonNullElse(separators, new String[]{ "\n\n", "\n", "。", "！", "？", "；", "，", " " });
    }

    /**
     * 入口：接收 Document 列表，返回切分后的 Document 列表
     */
    public List<Document> splitDocuments(List<Document> documents) {
        List<Document> result = new ArrayList<>();
        for (Document document : documents) {
            // 1. 获取原始文本
            String text = document.getText();
            if (!StringUtils.hasText(text)) {
                continue;
            }

            // 2. 执行核心切分逻辑 (返回 String 列表)
            List<String> baseChunks = recursiveSplit(text, 0);

            // 3. 应用重叠逻辑 (返回 String 列表)
            List<String> finalChunks = applyOverlap(baseChunks);

            // 4. 转换为 Document 对象，并继承元数据
            for (String chunkContent : finalChunks) {
                if (StringUtils.hasText(chunkContent)) {
                    Document chunkDoc = new Document(
                            UUID.randomUUID().toString(), // 生成唯一 ID
                            chunkContent,                 // 设置切分后的内容
                            document.getMetadata()        // 继承原始文档的元数据 (如 source, author 等)
                    );
                    result.add(chunkDoc);
                }
            }
        }
        return result;
    }

    // --- 以下逻辑保持不变，仅将返回类型明确为 String ---

    private List<String> recursiveSplit(String text, int separatorIndex) {
        List<String> chunks = new ArrayList<>();
        if (text.length() <= chunkSize) {
            chunks.add(text);
            return chunks;
        }
        if (separatorIndex >= separators.length) {
            for (int i = 0; i < text.length(); i += chunkSize) {
                chunks.add(text.substring(i, Math.min(text.length(), i + chunkSize)));
            }
            return chunks;
        }
        String separator = separators[separatorIndex];
        // 注意：split 可能会丢失分隔符，这里为了保持逻辑简单，后续拼接时补回
        String[] parts = text.split(java.util.regex.Pattern.quote(separator), -1);

        if (parts.length <= 1) {
            return recursiveSplit(text, separatorIndex + 1);
        }

        StringBuilder currentChunk = new StringBuilder();
        for (String part : parts) {
            String partWithSep = part + separator;
            if (currentChunk.length() + partWithSep.length() <= chunkSize) {
                currentChunk.append(partWithSep);
            } else {
                if (currentChunk.length() > 0) {
                    chunks.add(currentChunk.toString().trim());
                    currentChunk = new StringBuilder();
                }
                if (partWithSep.length() > chunkSize) {
                    chunks.addAll(recursiveSplit(partWithSep, separatorIndex + 1));
                } else {
                    currentChunk.append(partWithSep);
                }
            }
        }
        if (currentChunk.length() > 0) {
            chunks.add(currentChunk.toString().trim());
        }
        return chunks;
    }

    private List<String> applyOverlap(List<String> baseChunks) {
        if (baseChunks.size() <= 1 || chunkOverlap == 0) {
            return baseChunks;
        }
        List<String> overlappedChunks = new ArrayList<>();
        overlappedChunks.add(baseChunks.get(0));
        for (int i = 1; i < baseChunks.size(); i++) {
            String prevChunk = baseChunks.get(i - 1);
            String currChunk = baseChunks.get(i);
            int overlapStart = Math.max(0, prevChunk.length() - chunkOverlap);
            String overlapText = prevChunk.substring(overlapStart);
            overlappedChunks.add(overlapText + currChunk);
        }
        return overlappedChunks;
    }
}
