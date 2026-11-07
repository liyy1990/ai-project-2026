package com.ai.handler;

import com.ai.enums.ErrorTypeEnum;
import com.ai.utils.BaseResponse;
import com.ai.utils.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理：统一返回 BaseResponse，前端可直接展示 message
 */
@Slf4j
@RestControllerAdvice(basePackages = "com.ai.controller")
public class AiRagGlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public BaseResponse<Void> handleBusinessException(BusinessException e) {
        log.warn("[业务异常] code={}, message={}", e.getCode(), e.getMessage());
        return new BaseResponse<>(e.getCode(), null, e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public BaseResponse<Void> handleException(Exception e) {
        log.error("[系统异常]", e);
        String message = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
        return new BaseResponse<>(ErrorTypeEnum.SYSTEM_ERROR.getCode(), null, "系统异常：" + message);
    }
}
