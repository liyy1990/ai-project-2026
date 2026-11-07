package com.finance.infrastructure.handler;

import com.ai.enums.ErrorTypeEnum;
import com.ai.utils.BusinessException;
import com.ai.utils.BaseResponse;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.TypeMismatchException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@RestControllerAdvice(basePackages = "com.finance.controller")
public class FinanceGlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<BaseResponse<Object>> handleBusiness(BusinessException be) {
        int code = be.getCode();
        log.warn("[ai-finance][BusinessException] code={} msg={}", code, be.getMessage());
        HttpStatus status = mapCodeToStatus(code);
        return ResponseEntity.status(status).body(new BaseResponse<>(code, null, be.getMessage()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<BaseResponse<Object>> handleValid(MethodArgumentNotValidException e) {
        Map<String, String> errMap = new HashMap<>();
        for (FieldError error : e.getBindingResult().getFieldErrors()) {
            errMap.put(error.getField(), error.getDefaultMessage());
        }
        log.warn("[ai-finance][ParamValid] {}", errMap);
        BaseResponse<Object> resp = new BaseResponse<>(ErrorTypeEnum.PARAMS_ERROR.getCode(), errMap, "参数校验失败");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(resp);
    }

    @ExceptionHandler({
            ConstraintViolationException.class,
            MissingServletRequestParameterException.class,
            TypeMismatchException.class,
            HttpMessageNotReadableException.class,
            IllegalArgumentException.class
    })
    public ResponseEntity<BaseResponse<Object>> handleParam(Exception ex) {
        log.warn("[ai-finance][ParamEx] {} -> {}", ex.getClass().getSimpleName(), ex.getMessage());
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new BaseResponse<>(ErrorTypeEnum.PARAMS_ERROR.getCode(), null, ex.getMessage()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<BaseResponse<Object>> handleOther(Exception ex) {
        log.error("[ai-finance][UnexpectedEx] {} : {}", ex.getClass().getSimpleName(), ex.getMessage(), ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new BaseResponse<>(ErrorTypeEnum.SYSTEM_ERROR.getCode(), null, ex.getMessage()));
    }

    private HttpStatus mapCodeToStatus(int code) {
        if (code == ErrorTypeEnum.NOT_FOUND_ERROR.getCode()) return HttpStatus.NOT_FOUND;
        if (code == ErrorTypeEnum.PARAMS_ERROR.getCode() || code == ErrorTypeEnum.ERROR.getCode()) return HttpStatus.BAD_REQUEST;
        if (code == ErrorTypeEnum.NO_AUTH_ERROR.getCode() || code == ErrorTypeEnum.NOT_LOGIN_ERROR.getCode()) return HttpStatus.UNAUTHORIZED;
        if (code == ErrorTypeEnum.FORBIDDEN_ERROR.getCode()) return HttpStatus.FORBIDDEN;
        if (code == ErrorTypeEnum.SYSTEM_ERROR.getCode() || code == ErrorTypeEnum.OPERATION_ERROR.getCode()
                || code == ErrorTypeEnum.UPDATE_ERROR.getCode() || code == ErrorTypeEnum.DELETE_ERROR.getCode()) return HttpStatus.INTERNAL_SERVER_ERROR;
        return HttpStatus.OK;
    }
}
