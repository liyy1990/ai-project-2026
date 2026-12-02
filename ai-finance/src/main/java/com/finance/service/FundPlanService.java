package com.finance.service;

import com.ai.pojo.resp.PageResponse;
import com.finance.entity.FundPlan;
import com.finance.pojo.dto.FundPlanPageDto;

import java.util.List;

/**
 * 资金计划服务
 */
public interface FundPlanService {

    /** 分页查询（非 admin 仅查本人创建的数据） */
    PageResponse<FundPlan> pageQuery(FundPlanPageDto dto);

    /** 新增（created_by/updated_by 自动填当前用户） */
    boolean addPlan(FundPlan fundPlan);

    /** 更新（updated_by 自动填当前用户；非 admin 仅能更新本人创建的数据） */
    boolean updatePlan(FundPlan fundPlan);

    /** 按 ids 批量删除（非 admin 仅能删除本人创建的数据，否则整体拒绝） */
    boolean deleteByIds(List<Long> ids);

    /** 按 id 查详情（非 admin 仅本人创建可见，否则返回 null） */
    FundPlan detail(Long id);
}
