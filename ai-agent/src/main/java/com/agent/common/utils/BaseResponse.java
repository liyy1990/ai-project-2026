package com.agent.common.utils;

import com.ai.enums.ErrorTypeEnum;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
public class BaseResponse<T> implements Serializable {

    private int code;

    private T data;

    private String message;

    public BaseResponse(int code, T data, String message) {
        this.code = code;
        this.data = data;
        this.message = message;
    }


    public BaseResponse(int code, T data) {
        this(code, data, "");
    }

    public BaseResponse(ErrorTypeEnum errorCode) {
        this(errorCode.getCode(), null, errorCode.getMessage());
    }

    public BaseResponse(String message){
        this.message = message;
    }


    public static <T> BaseResponse<T> success(ErrorTypeEnum errorTypeEnum, T data) {
        return new BaseResponse<>(errorTypeEnum.getCode(), data, errorTypeEnum.getMessage());
    }

    /** 通用失败返回（code + message） */
    public static <T> BaseResponse<T> fail(int code, String message) {
        return new BaseResponse<>(code, null, message != null ? message : "");
    }

    /** 通过枚举失败返回 */
    public static <T> BaseResponse<T> fail(ErrorTypeEnum errorTypeEnum, String message) {
        String msg = message == null || message.isEmpty() ? errorTypeEnum.getMessage() : message;
        return new BaseResponse<>(errorTypeEnum.getCode(), null, msg);
    }
}