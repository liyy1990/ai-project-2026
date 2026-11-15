package com.ai.aspect;

import com.ai.aspect.interceptor.jwt.BaseContext;
import com.ai.entity.OperateLog;
import com.ai.enums.OperateTypeEnum;
import com.ai.service.OperateLogService;
import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Date;
import java.util.regex.Pattern;

/**
 * 操作日志切面：覆盖 ai-rag 全部 Controller 接口，
 * 仅记录编辑类（增删改）与模型访问类，查询类不落库。
 */
@Slf4j
@Aspect
@Component
public class LoggerAspect {

    /** 参数/响应落库最大长度，避免大字段撑爆日志表 */
    private static final int MAX_TEXT_LENGTH = 2000;

    /** 敏感字段脱敏规则，覆盖密码、令牌等明文参数 */
    private static final Pattern SENSITIVE_PATTERN = Pattern.compile(
            "(?i)((?:password|passwd|pwd|token|secret|authorization)\\s*[=:]\\s*)([^,;\\s)\\]]+)");

    @Autowired
    private OperateLogService operateLogService;

    @Around("execution(public * com.ai.controller..*.*(..))")
    public Object around(ProceedingJoinPoint joinPoint) throws Throwable {
        OperateTypeEnum operateType = resolveType(joinPoint);
        // 查询类接口与无法判定的内部调用不记录，避免日志表被只读请求淹没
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

    /**
     * 解析操作类型：优先读方法上的 @LoggerRecord(type)，否则按接口路径推断
     */
    private OperateTypeEnum resolveType(ProceedingJoinPoint joinPoint) {
        Method method = ((MethodSignature) joinPoint.getSignature()).getMethod();
        LoggerRecord anno = method.getAnnotation(LoggerRecord.class);
        if (anno == null && joinPoint.getTarget() != null) {
            Method targetMethod = AopUtils.getMostSpecificMethod(method, joinPoint.getTarget().getClass());
            anno = targetMethod.getAnnotation(LoggerRecord.class);
        }
        return OperateTypeResolver.resolve(anno);
    }

    private void saveLog(ProceedingJoinPoint joinPoint, OperateTypeEnum operateType,
                         Object result, Throwable error, long costMs) {
        try {
            OperateLog operateLog = new OperateLog();
            operateLog.setClassName(joinPoint.getTarget().getClass().getSimpleName());
            operateLog.setMethodName(joinPoint.getSignature().getName());
            operateLog.setOperateType(operateType.name());
            operateLog.setOperateUser(BaseContext.getCurrentUserName());
            operateLog.setRequestTime(new Date());
            operateLog.setOperateTime(LocalDate.now());
            operateLog.setCostMs(costMs);
            operateLog.setRequestParams(truncate(maskSensitive(Arrays.toString(joinPoint.getArgs()))));
            if (error != null) {
                operateLog.setResponse(truncate("ERROR: " + error.getMessage()));
            } else {
                operateLog.setResponse(truncate(serializeResponse(result)));
            }
            operateLogService.save(operateLog);
        } catch (Exception e) {
            // 日志落库失败不能影响业务请求
            log.warn("[操作日志] 落库失败: {}", e.getMessage());
        }
    }

    private String serializeResponse(Object result) {
        if (result == null) {
            return null;
        }
        // SSE 流式响应无法序列化，只记录标识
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
