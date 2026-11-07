package com.finance.enums;

import lombok.Getter;

@Getter
public enum FinanceRedisKeyEnum {
    AGENT_THREAD("finance:agent:thread:", "金融 Agent checkpoint 持久化前缀");

    private final String prefix;
    private final String desc;

    FinanceRedisKeyEnum(String prefix, String desc) {
        this.prefix = prefix;
        this.desc = desc;
    }
}
