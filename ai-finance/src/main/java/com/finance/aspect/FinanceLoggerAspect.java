package com.finance.aspect;

import com.ai.aspect.OperateTypeResolver;
import com.ai.enums.OperateTypeEnum;
import com.finance.entity.OperateLog;
import com.finance.infrastructure.interceptor.UserContextHolder;
import com.finance.mapper.OperateLogMapper;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.reactivestreams.Publisher;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Date;
import java.util.regex.Pattern;

/**
 * 金融操作审计切面。覆盖 ai-finance 全部 Controller 接口，
 * 仅记录编辑类与模型访问类，查询类不落库；标注 @FinanceLoggerRecord 的接口始终记录且保留自定义描述。
 */
@Slf4j
@Aspect
@Component
public class FinanceLoggerAspect {

    private static final int MAX_TEXT_LENGTH = 2000;

    private static final Pattern SENSITIVE_PATTERN = Pattern.compile(
            "(?i)((?:password|passwd|pwd|token|secret|authorization)\\s*[=:]\\s*)([^,;\\s)\\]]+)");

    @Autowired
    private OperateLogMapper operateLogMapper;

    @Around("@annotation(com.finance.aspect.FinanceLoggerRecord) || execution(public * com.finance.controller..*.*(..))")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        Method method = ((MethodSignature) pjp.getSignature()).getMethod();
        FinanceLoggerRecord anno = method.getAnnotation(FinanceLoggerRecord.class);
        OperateTypeEnum operateType = OperateTypeResolver.resolve(null);
        if (anno == null && (operateType == OperateTypeEnum.QUERY || operateType == OperateTypeEnum.AUTO)) {
            return pjp.proceed();
        }
        if (operateType == OperateTypeEnum.QUERY || operateType == OperateTypeEnum.AUTO) {
            // 显式标注的审计接口本身属于模型/Agent 调用
            operateType = OperateTypeEnum.MODEL;
        }

        long start = System.currentTimeMillis();
        Throwable error = null;
        Object result = null;
        try {
            result = pjp.proceed();
            return result;
        } catch (Throwable t) {
            error = t;
            throw t;
        } finally {
            saveLog(pjp, anno, operateType, result, error, System.currentTimeMillis() - start);
        }
    }

    private void saveLog(ProceedingJoinPoint pjp, FinanceLoggerRecord anno, OperateTypeEnum operateType,
                         Object result, Throwable error, long costMs) {
        try {
            OperateLog logEntity = new OperateLog();
            // 标注接口优先使用注解中的 Agent 名称与操作描述
            logEntity.setClassName(anno != null && !anno.agentName().isEmpty()
                    ? anno.agentName() : pjp.getTarget().getClass().getSimpleName());
            logEntity.setMethodName(anno != null && !anno.action().isEmpty()
                    ? anno.action() : pjp.getSignature().getName());
            logEntity.setOperateType(operateType.name());
            String operator = UserContextHolder.getCurrentUserName();
            logEntity.setOperateUser(operator == null ? "anonymous" : operator);
            logEntity.setRequestTime(new Date());
            logEntity.setOperateTime(new Date());
            logEntity.setCostMs(costMs);
            logEntity.setRequestParams(truncate(maskSensitive(Arrays.toString(pjp.getArgs()))));
            if (error != null) {
                logEntity.setResponse(truncate("ERROR: " + error.getMessage()));
            } else {
                logEntity.setResponse(truncate(serializeResponse(result)));
            }
            operateLogMapper.insert(logEntity);
        } catch (Exception e) {
            log.warn("[ai-finance] 审计日志落库失败: {}", e.getMessage());
        }
    }

    private String serializeResponse(Object result) {
        if (result == null) {
            return "OK";
        }
        // 流式响应（Flux 等）无法直接序列化，只记录标识
        if (result instanceof Publisher) {
            return "流式响应（异步推送）";
        }
        if (result instanceof byte[]) {
            return "二进制数据（" + ((byte[]) result).length + " bytes）";
        }
        try {
            return String.valueOf(result);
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
