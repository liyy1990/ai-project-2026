package com.agent.pojo.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 中断会话轻量 DTO
 * <p>
 * 仅保留 InterruptionMetadata 中 Controller 真正需要的字段（node + metadata），
 * 避免直接序列化 InterruptionMetadata（含 OverAllState/KeyStrategy 等不可序列化字段）。
 *
 * @author ai-agent
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class InterruptionSession implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 中断节点 ID
     */
    private String node;

    /**
     * 中断提示消息
     */
    private String message;

    /**
     * 中断元数据（score_summary、interview_questions、offer_content 等）
     */
    private Map<String, Object> metadata = new LinkedHashMap<>();

    /**
     * 从元数据中按 key 取值
     */
    public Object get(String key) {
        return metadata == null ? null : metadata.get(key);
    }
}
