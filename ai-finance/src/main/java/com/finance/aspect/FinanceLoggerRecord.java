package com.finance.aspect;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 金融操作审计注解。标注在 Controller 方法上，自动记录操作日志到 ai_operate_log 表
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface FinanceLoggerRecord {
    /** 操作描述，如 "知识库文件上传"、"ReAct Agent 对话" */
    String action();
    /** Agent 名称，ReAct Agent 填具体名，RAG 对话填 "FinanceRagAgent" */
    String agentName() default "";
}
