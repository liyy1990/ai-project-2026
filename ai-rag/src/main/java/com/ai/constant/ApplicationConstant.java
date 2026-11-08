package com.ai.constant;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
public class ApplicationConstant {
    public final static String API_VERSION = "/api/v1";

    public static final String DEFAULT_PASSWORD = "ai1234";
    public static final String USER_NAME = "userName";
    public static final String ROLE = "role";

    public static final String HTTP = "http://";
    public static final String HTTPS = "https://";

    public static final String SLASH = "/";
    public static final String COLON = ":";


    //热词KEY
    public static final String HOT_WORD_CACHE = "hot_word_cache_key";
    // 热词 ZSet（实时计数，score 为词频）
    public static final String HOT_WORD_ZSET = "hot_word_zset";
    //RAG主题KEY
    public static final String RAG_TOPIC_CACHE = "rag_topic_cache_key";
}
