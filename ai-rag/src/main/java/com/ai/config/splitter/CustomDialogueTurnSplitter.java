/*
package com.ai.config.splitter;

import dev.langchain4j.data.document.DefaultDocument;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.message.ChatMessage;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

*/
/**
 * @Author LiYuanYuan
 * @Description: 自定义 对话轮次分块器：确保“一问一答”不被切断
 * @Version 1.0
 *//*

public class CustomDialogueTurnSplitter {
    private final int turnWindowSize;

    public CustomDialogueTurnSplitter(int turnWindowSize) {
        this.turnWindowSize = turnWindowSize;
    }

    */
/**
     * 将对话消息列表按轮次切分
     *//*

    public List<Document> splitDialogue(List<ChatMessage> messages) {
        List<Document> chunks = new ArrayList<>();
        if (messages == null || messages.isEmpty()) return chunks;

        for (int i = 0; i < messages.size(); i += turnWindowSize) {
            int end = Math.min(i + turnWindowSize, messages.size());
            List<ChatMessage> turnWindow = messages.subList(i, end);
            
            // 拼接对话内容，保留角色标识
            String chunkText = turnWindow.stream()
                    .map(msg -> msg.type() + ": " + msg.toString())
                    .collect(Collectors.joining("\n"));

            chunks.add( new DefaultDocument(chunkText));
        }
        return chunks;
    }
}
*/
