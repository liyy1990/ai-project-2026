package com.ai.enums;

import lombok.Getter;

/**
 * @Author LiYuanYuan
 * @Description TODO
 * @Version 1.0
 */
@Getter
public enum StatusEnum {
    ENABLE(1, "正常"),
    DISABLE(0, "锁定");

    StatusEnum(int code, String message) {
        this.code = code;
        this.message = message;
    }

    private int code;
    private String message;


}
