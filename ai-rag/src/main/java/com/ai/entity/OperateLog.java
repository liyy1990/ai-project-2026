package com.ai.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.Date;

/**
 * @Author LiYuanYuan
 * @Description: 操作日志实体类
 * @Version 1.0
 */
@TableName(value ="ai_operate_log")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OperateLog {
    /**
     * id
     */
    @TableId
    private Long id;

    /**
     * 类名
     */
    private String className;

    /**
     * 方法名
     */
    private String methodName;

    /**
     * 请求时间戳
     */
    private Date requestTime;

    /**
     * 请求参数
     */
    private String requestParams;

    /**
     * 响应结果
     */
    private String response;

    /**
     * 操作类型：EDIT 编辑类 / MODEL 模型访问类
     */
    private String operateType;

    /**
     * 耗时（毫秒）
     */
    private Long costMs;

    /**
     * 操作时间
     */
    private LocalDate operateTime;

    /**
     * 操作建人
     */
    private String operateUser;
}
