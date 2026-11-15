package com.agent.aspect;

import com.agent.infrastructure.interceptor.UserContextHolder;
import com.agent.infrastructure.mapper.OperateLogMapper;
import com.ai.aspect.OperateTypeResolver;
import com.ai.entity.OperateLog;
import com.ai.enums.OperateTypeEnum;
import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Date;
import java.util.regex.Pattern;

/**
 * Agent 操作日志切面：覆盖 ai-agent 全部 Controller 接口，
 * 仅记录编辑类与模型访问类，查询类不落库，与 ai-rag 共用 ai_operate_log 与分类规则。
 */
@Slf4j
@Aspect
@Component
public class OperateLogAspect {

    private static final int MAX_TEXT_LENGTH = 2000;

    private static final Pattern SENSITIVE_PATTERN = Pattern.compile(
            "(?i)((?:password|passwd|pwd|token|secret|authorization)\\s*[=:]\\s*)([^,;\\s)\\]]+)");

    @Autowired
    private OperateLogMapper operateLogMapper;

    @Around("execution(public * com.agent.controller..*.*(..))")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        OperateTypeEnum operateType = OperateTypeResolver.resolve(null);
        if (operateType == OperateTypeEnum.QUERY || operateType == OperateTypeEnum.AUTO) {
            return joinPoint.proceed();
        }

        long start = System.currentTimeMillis();
        Throwable error = null;
        Object result = null;
        try {
            result = joinPoint.proceed();
            return result;
        } catch (Throwable t) {
            error = t;
            throw t;
        } finally {
            saveLog(joinPoint, operateType, result, error, System.currentTimeMillis() - start);
        }
    }

    private void saveLog(ProceedingJoinPoint joinPoint, OperateTypeEnum operateType,
                         Object result, Throwable error, long costMs) {
        try {
            OperateLog operateLog = new OperateLog();
            operateLog.setClassName(joinPoint.getTarget().getClass().getSimpleName());
            operateLog.setMethodName(joinPoint.getSignature().getName());
            operateLog.setOperateType(operateType.name());
            String operator = UserContextHolder.getCurrentUserName();
            operateLog.setOperateUser(operator == null ? "anonymous" : operator);
            operateLog.setRequestTime(new Date());
            operateLog.setOperateTime(LocalDate.now());
            operateLog.setCostMs(costMs);
            operateLog.setRequestParams(truncate(maskSensitive(Arrays.toString(joinPoint.getArgs()))));
            if (error != null) {
                operateLog.setResponse(truncate("ERROR: " + error.getMessage()));
            } else {
                operateLog.setResponse(truncate(serializeResponse(result)));
            }
            operateLogMapper.insert(operateLog);
        } catch (Exception e) {
            // 日志落库失败不能影响业务请求
            log.warn("[Agent 操作日志] 落库失败: {}", e.getMessage());
        }
    }

    private String serializeResponse(Object result) {
        if (result == null) {
            return null;
        }
        if (result instanceof SseEmitter) {
            return "SSE 流式响应（异步推送）";
        }
        if (result instanceof byte[]) {
            return "二进制数据（" + ((byte[]) result).length + " bytes）";
        }
        try {
            return JSON.toJSONString(result);
        } catch (Exception e) {
            return "响应序列化失败: " + result.getClass().getSimpleName();
        }
    }

    private String maskSensitive(String text) {
        if (text == null) {
            return null;
        }
        return SENSITIVE_PATTERN.matcher(text).replaceAll("$1***");
    }

    private String truncate(String text) {
        if (text == null || text.length() <= MAX_TEXT_LENGTH) {
            return text;
        }
        return text.substring(0, MAX_TEXT_LENGTH) + "...(已截断)";
    }
}
