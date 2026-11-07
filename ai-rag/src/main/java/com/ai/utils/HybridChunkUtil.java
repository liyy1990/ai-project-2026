/*
package com.ai.utils;

import com.ai.config.DialogueTurnSplitter;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.segment.TextSegment;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

*/
/**
 * 混合分块服务 (Hybrid Chunking Service)
 */
/*

@Service
public class HybridChunkUtil {

    // 注入 Spring AI 的分块器
    private final TokenTextSplitter fixedSizeSplitter;
    private final TokenTextSplitter structureAwareSplitter;

    // 注入 LangChain4j 的分块器
    private final DocumentSplitter recursiveSplitter;
    private final DocumentSplitter childSplitter;
    private final DialogueTurnSplitter dialogueSplitter;

    @Autowired
    public HybridChunkUtil(
            @Qualifier("fixedSizeSplitter") TokenTextSplitter fixedSizeSplitter,
            @Qualifier("recursiveSplitter") DocumentSplitter recursiveSplitter,
            @Qualifier("structureAwareSplitter") TokenTextSplitter structureAwareSplitter,
            @Qualifier("childSplitter") DocumentSplitter childSplitter,
            @Qualifier("dialogueSplitter") DialogueTurnSplitter dialogueSplitter) {
        this.fixedSizeSplitter = fixedSizeSplitter;
        this.recursiveSplitter = recursiveSplitter;
        this.structureAwareSplitter = structureAwareSplitter;
        this.childSplitter = childSplitter;
        this.dialogueSplitter = dialogueSplitter;
    }

    */
/**
     * 入口方法：根据文档元数据自动选择分块策略
     * 
     * @param documents 待处理的 Spring AI 文档列表
     * @return 分块后的 Spring AI 文档列表
     *//*

    public List<org.springframework.ai.document.Document> processDocuments(List<org.springframework.ai.document.Document> documents,String filename) {
        return documents.stream()
                .flatMap(doc -> {
                    // 执行分块并转换回 Spring AI 格式
                    List<org.springframework.ai.document.Document> chunks = splitDocument(doc, filename);
                    return chunks.stream();
                })
                .collect(Collectors.toList());
    }

    */
/**
     * 类型识别逻辑
     *//*

    private List<org.springframework.ai.document.Document>  splitDocument(org.springframework.ai.document.Document doc,String filename) {

        // 规则 1: 对话/聊天记录
        if (filename.contains("chat") || filename.contains("dialogue")) {
            // 对话分块：需要特殊处理，因为 LangChain4j 的 DialogueTurnSplitter 可能需要特定的输入格式
            // 这里假设 DialogueTurnSplitter 有一个接受 String 的方法，或者你需要先将 doc 转为 ChatMessage 列表
            // 为演示方便，这里暂时回退到递归分块，实际项目中请调用 dialogueSplitter.splitDialogue(...)
            return convertFromLangChain(recursiveSplitter.splitAll(convertToLangChain(doc)));
        }

        // 规则 2: 结构化文档 (Markdown, HTML)
        if (filename.endsWith(".md") || filename.endsWith(".html") || filename.contains("manual")) {
            // 结构感知分块：利用 Spring AI 的 TokenTextSplitter (配置了 keepSeparator)
            return structureAwareSplitter.apply(List.of(doc));
        }

        // 规则 3: 简短问答 (FAQ)
        if (filename.contains("faq") || filename.contains("qa")) {
            // 固定大小分块：适合短文本，速度快
            return fixedSizeSplitter.apply(List.of(doc));
        }

        // 规则 4: 默认通用文档
        // 递归字符分块：万金油策略，处理长文档效果最好
        return convertFromLangChain(recursiveSplitter.splitAll(convertToLangChain(doc)));
    }

    // --- 辅助方法：Spring AI 与 LangChain4j 对象转换 ---
    private List<org.springframework.ai.document.Document> convertFromLangChain(List<TextSegment> lcDocs) {
        return lcDocs.stream()
                .map(lc -> new org.springframework.ai.document.Document(lc.text(), lc.metadata().toMap()))
                .collect(Collectors.toList());
    }

    private List<Document> convertToLangChain(org.springframework.ai.document.Document saDoc) {
        return List.of(Document.from(saDoc.getText(), new dev.langchain4j.data.document.Metadata(saDoc.getMetadata())));
    }
}
*/
