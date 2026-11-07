package com.ai.aspect;

import com.ai.aspect.interceptor.jwt.BaseContext;
import com.ai.entity.OperateLog;
import com.ai.service.OperateLogService;
import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Date;

/**
 * @Author LiYuanYuan
 * @Description: 操作记录
 * @Version 1.0
 */
@Slf4j
@Aspect
@Component
public class LoggerAspect {

    @Autowired
    private OperateLogService operateLogService;

    @Pointcut("@annotation(logRecord)")
    public void saveOperateLog(LoggerRecord logRecord){

    }

    @AfterReturning(value = "saveOperateLog(logRecord)",argNames = "joinPoint,logRecord,result",returning = "result")
    public void logBefore(JoinPoint joinPoint, LoggerRecord logRecord, Object result){
        OperateLog operateLog = new OperateLog();
        operateLog.setClassName(joinPoint.getTarget().getClass().getSimpleName());
        operateLog.setMethodName(joinPoint.getSignature().getName());
        operateLog.setRequestTime(new Date());
        operateLog.setOperateUser(BaseContext.getCurrentUserName());
        Object[] args = joinPoint.getArgs();
        operateLog.setRequestParams(Arrays.toString(args));
        if (result!=null){
            operateLog.setResponse(JSON.toJSONString(result));
        }
        operateLogService.save(operateLog);
    }

}
