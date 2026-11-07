package com.ai.utils;

import com.ai.enums.ErrorTypeEnum;

public class ResultUtils {

    /**
     * 成功
     */
    public static <T> BaseResponse<T> success(T data) {
        return new BaseResponse<>(0, data, "ok");
    }

    public static <T> BaseResponse<T> success(T data,String message) {
        return new BaseResponse<>(0, data, message);
    }
    /**
     * 失败
     */
    public static BaseResponse error(ErrorTypeEnum errorCode) {
        return new BaseResponse<>(errorCode);
    }

    public static BaseResponse error(int code, String message) {
        return new BaseResponse(code, null, message);
    }

    public static BaseResponse error(ErrorTypeEnum errorCode, String message) {
        return new BaseResponse(errorCode.getCode(), null, message);
    }
}