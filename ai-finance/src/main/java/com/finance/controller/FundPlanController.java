package com.finance.controller;

import com.ai.enums.ErrorTypeEnum;
import com.ai.pojo.resp.PageResponse;
import com.ai.utils.BaseResponse;
import com.ai.utils.ResultUtils;
import com.finance.aspect.FinanceLoggerRecord;
import com.finance.constant.ApplicationConstant;
import com.finance.entity.FundPlan;
import com.finance.pojo.dto.FundPlanPageDto;
import com.finance.service.FundPlanService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 资金计划管理
 */
@Slf4j
@RestController
@RequestMapping(ApplicationConstant.API_VERSION + "/fundPlan")
@Tag(name = "FundPlanController", description = "资金计划管理接口")
public class FundPlanController {

    @Autowired
    private FundPlanService fundPlanService;

    @Operation(summary = "分页查询资金计划")
    @PostMapping("/page")
    @FinanceLoggerRecord(action = "资金计划分页查询")
    public BaseResponse page(@RequestBody FundPlanPageDto dto) {
        PageResponse<FundPlan> response = fundPlanService.pageQuery(dto);
        return ResultUtils.success(response);
    }

    @Operation(summary = "新增资金计划")
    @PostMapping("/add")
    @FinanceLoggerRecord(action = "资金计划新增")
    public BaseResponse add(@RequestBody FundPlan fundPlan) {
        log.info("新增资金计划：{}", fundPlan);
        boolean save = fundPlanService.addPlan(fundPlan);
        if (save) {
            return ResultUtils.success(true);
        }
        return ResultUtils.error(ErrorTypeEnum.ERROR, "新增失败");
    }

    @Operation(summary = "更新资金计划")
    @PostMapping("/update")
    @FinanceLoggerRecord(action = "资金计划更新")
    public BaseResponse update(@RequestBody FundPlan fundPlan) {
        log.info("更新资金计划：{}", fundPlan);
        boolean update = fundPlanService.updatePlan(fundPlan);
        if (update) {
            return ResultUtils.success(true);
        }
        return ResultUtils.error(ErrorTypeEnum.UPDATE_ERROR, "更新失败：数据不存在或无权限操作");
    }

    @Operation(summary = "批量删除资金计划")
    @PostMapping("/delete")
    @FinanceLoggerRecord(action = "资金计划删除")
    public BaseResponse delete(@RequestParam("ids") List<Long> ids) {
        log.info("删除资金计划：ids={}", ids);
        boolean delete = fundPlanService.deleteByIds(ids);
        if (delete) {
            return ResultUtils.success("删除成功");
        }
        return ResultUtils.error(ErrorTypeEnum.DELETE_ERROR, "删除失败：数据不存在或无权限操作");
    }

    @Operation(summary = "资金计划详情")
    @PostMapping("/detail")
    @FinanceLoggerRecord(action = "资金计划详情")
    public BaseResponse detail(@RequestParam("id") Long id) {
        FundPlan plan = fundPlanService.detail(id);
        if (plan == null) {
            return ResultUtils.error(ErrorTypeEnum.NOT_FOUND_ERROR, "数据不存在或无权限查看");
        }
        return ResultUtils.success(plan);
    }
}
