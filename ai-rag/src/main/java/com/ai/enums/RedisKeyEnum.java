package com.ai.enums;

import lombok.Getter;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Getter
public enum RedisKeyEnum {
    RAG_TOPIC_CACHE("rag_topic_cache", "RAG主题缓存", 60 * 30);

    private String key;
    private String desc;
    private long time;

    RedisKeyEnum(String key, String desc, long time) {
        this.key = key;
        this.desc = desc;
        this.time = time;
    }
}
