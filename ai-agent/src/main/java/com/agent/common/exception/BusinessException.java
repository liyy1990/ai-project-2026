package com.agent.common.exception;

import com.ai.enums.ErrorTypeEnum;

/**
 * @Author LiYuanYuan
 * @Description 业务系统异常
 * @Version 1.0
 */
public class BusinessException extends RuntimeException {
    private int code;

    private String message;

    public BusinessException(ErrorTypeEnum typeEnum) {
        super(typeEnum.getMessage());
        this.code = typeEnum.getCode();
        this.message = typeEnum.getMessage();
    }

    public BusinessException(ErrorTypeEnum typeEnum, String message) {
        super(message);
        this.code = typeEnum.getCode();
        this.message = message;
    }

    public BusinessException(String message) {
        super(message);
        this.code = ErrorTypeEnum.ERROR.getCode();
        this.message = message;
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
        this.message = message;
    }

    public BusinessException(int code, String message, Throwable throwable) {
        super(message,throwable);
        this.code = code;
        this.message = message;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    @Override
    public String getMessage() {
        return message != null ? message : super.getMessage();
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
