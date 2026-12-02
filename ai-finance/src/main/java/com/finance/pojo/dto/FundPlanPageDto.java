package com.finance.pojo.dto;

import com.ai.pojo.dto.PageQueryDTO;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 资金计划分页查询参数
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class FundPlanPageDto extends PageQueryDTO {

    /** 计划编号（模糊） */
    private String planNo;

    /** 计划名称（模糊） */
    private String planName;

    /** 状态：1-待审批 2-已生效 3-已关闭（精确） */
    private Integer status;
}
