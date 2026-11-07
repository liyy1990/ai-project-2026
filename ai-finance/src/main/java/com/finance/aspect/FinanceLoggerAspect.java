package com.finance.aspect;

import com.finance.entity.OperateLog;
import com.finance.infrastructure.interceptor.UserContextHolder;
import com.finance.mapper.OperateLogMapper;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.util.Date;

/**
 * 金融操作审计切面。标注 @FinanceLoggerRecord 的方法自动记录操作日志到 ai_operate_log 表。
 */
@Slf4j
@Aspect
@Component
public class FinanceLoggerAspect {

    @Autowired
    private OperateLogMapper operateLogMapper;

    @Around("@annotation(com.finance.aspect.FinanceLoggerRecord)")
    public Object around(ProceedingJoinPoint pjp) throws Throwable {
        MethodSignature sig = (MethodSignature) pjp.getSignature();
        Method method = sig.getMethod();
        FinanceLoggerRecord anno = method.getAnnotation(FinanceLoggerRecord.class);
        long start = System.currentTimeMillis();
        String operator = UserContextHolder.getCurrentUserName();
        if (operator == null) operator = "anonymous";

        try {
            Object result = pjp.proceed();
            saveLog(anno.action(), anno.agentName(), operator, null, start);
            return result;
        } catch (Throwable t) {
            saveLog(anno.action(), anno.agentName(), operator, t.getMessage(), start);
            throw t;
        }
    }

    private void saveLog(String action, String agentName, String operator, String error, long start) {
        long costMs = System.currentTimeMillis() - start;
        try {
            OperateLog logEntity = new OperateLog();
            logEntity.setClassName(agentName);              // Agent 名称
            logEntity.setMethodName(action);                // 操作描述
            logEntity.setOperateUser(operator);             // 操作人
            logEntity.setResponse(error != null ? ("ERROR: " + error) : "OK"); // 执行详情
            logEntity.setCostMs(costMs);                    // 耗时
            logEntity.setRequestTime(new Date());
            logEntity.setOperateTime(new Date());
            operateLogMapper.insert(logEntity);
        } catch (Exception e) {
            log.warn("[ai-finance] 审计日志落库失败: {}", e.getMessage());
        }
    }
}
