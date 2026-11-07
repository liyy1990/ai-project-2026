package com.agent.common.enums;

import lombok.Getter;

import java.util.concurrent.TimeUnit;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Getter
public enum RedisEnums {
    // HR招聘 相关
    APPROVE_REJECTED("approve_rejected", "审批拒绝原因", 24 * 60L * 60L),
    APPROVE_INTERRUPTED("approve_interrupted", "审批中断会话", 24 * 60L * 60L),
    // token 相关
    TOKEN_USAGE_KEY("token_usage", "token用量", 7 * 24 * 60 * 60),
    ;


    RedisEnums(String code, String desc, long ttl) {
        this.code = code;
        this.desc = desc;
        this.ttl = ttl;
        this.unit = TimeUnit.SECONDS;
    }

    private String code;

    private String desc;

    private long ttl;

    private TimeUnit unit;
}
