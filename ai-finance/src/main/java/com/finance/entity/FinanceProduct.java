package com.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("finance_product")
public class FinanceProduct implements Serializable {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String productName;
    /** 年化利率 % */
    private BigDecimal rate;
    /** 期限（月） */
    private Integer period;
    private String riskLevel;
    private String description;
    private LocalDateTime createTime;
}
