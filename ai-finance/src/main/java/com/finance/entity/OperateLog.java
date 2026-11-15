package com.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 操作日志表（金融模块复用）
 *
 * <p>金融模块操作审计统一落库 ai_operate_log：
 * className 存 Agent 名称，methodName 存操作描述，
 * response 存执行详情，operateUser 存操作人。</p>
 */
@Data
@TableName("ai_operate_log")
public class OperateLog implements Serializable {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 类名 / Agent 名称（对应原 agentName） */
    private String className;

    /** 方法名 / 操作描述（对应原 action） */
    private String methodName;

    /** 请求时间戳 */
    private Date requestTime;

    /** 请求参数 */
    private String requestParams;

    /** 响应结果 / 执行详情（对应原 detail） */
    private String response;

    /** 会话 / 线程 ID —— 新增字段，需 DB 同步加 thread_id */
    private String threadId;

    /** 耗时（毫秒）—— 新增字段，需 DB 同步加 cost_ms */
    private Long costMs;

    /** 操作类型：EDIT 编辑类 / MODEL 模型访问类 —— 新增字段，需 DB 同步加 operate_type */
    private String operateType;

    /** 操作时间 */
    private Date operateTime;

    /** 操作人（对应原 operator） */
    private String operateUser;
}
