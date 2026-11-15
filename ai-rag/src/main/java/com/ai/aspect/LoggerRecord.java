package com.ai.aspect;

import com.ai.enums.OperateTypeEnum;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 操作日志标注：默认按接口路径自动识别类型，
 * 特殊接口可通过 {@link #type()} 显式指定（如内置模型调用被判定为编辑类时强制改为模型访问类）。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface LoggerRecord {
    String value() default "";

    /**
     * 操作类型，AUTO 表示由 {@link OperateTypeResolver} 推断
     */
    OperateTypeEnum type() default OperateTypeEnum.AUTO;
}
