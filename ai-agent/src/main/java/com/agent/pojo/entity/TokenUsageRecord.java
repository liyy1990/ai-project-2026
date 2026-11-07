package com.agent.pojo.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Token 用量明细：每次模型调用（含流式聚合后的最终 usage）落一条记录
 */
@Data
@TableName("token_usage_record")
public class TokenUsageRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 业务场景：travel / recruitment / sql / agent / async 等 */
    private String scene;

    /** 会话线程 ID（可定位到具体对话，异步链路可能为空） */
    private String threadId;

    /** 模型名，如 qwen-max */
    private String model;

    /** 输入 tokens */
    private Integer promptTokens;

    /** 输出 tokens */
    private Integer completionTokens;

    /** 合计 tokens */
    private Integer totalTokens;

    /** 本次调用估算成本（元，按费率表计算） */
    private BigDecimal cost;

    private LocalDateTime createTime;
}
