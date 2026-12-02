package com.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 资金计划表
 */
@Data
@TableName("fund_plan")
public class FundPlan implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    /** 计划编号 */
    private String planNo;
    /** 计划名称 */
    private String planName;
    /** 计划开始日期 */
    private LocalDate startDate;
    /** 计划结束日期 */
    private LocalDate endDate;
    /** 计划总金额（列名 total_anount 为业务定义拼写，保持不变） */
    private BigDecimal totalAnount;
    /** 归属资金方：1-资金 2-增信 */
    private Long departmentId;
    /** 状态：1-待审批 2-已生效 3-已关闭 */
    private Integer status;
    /** 创建人（ai_user.id） */
    private Long createdBy;
    /** 更新人（ai_user.id） */
    private Long updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
