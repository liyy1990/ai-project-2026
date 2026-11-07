package com.agent.controller.token;

import com.ai.enums.ErrorTypeEnum;
import com.agent.common.constant.ApplicationConstant;
import com.agent.common.utils.BaseResponse;
import com.agent.pojo.entity.TokenUsageRecord;
import com.agent.controller.token.service.TokenUsageService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Token 成本管控查询接口（仅监控，不做配额限制）
 */
@Tag(name = "Token 成本管控", description = "模型 token 用量与成本的监控查询")
@RestController
@RequestMapping(ApplicationConstant.API_VERSION + "/token/usage")
@RequiredArgsConstructor
public class TokenUsageController {

    private final TokenUsageService tokenUsageService;

    @Operation(summary = "当日实时累计")
    @GetMapping("/today")
    public BaseResponse<Map<Object, Object>> today() {
        Map<Object, Object> todaySummary = tokenUsageService.todaySummary();
        return BaseResponse.success(ErrorTypeEnum.SUCCESS, todaySummary);
    }

    @Operation(summary = "区间汇总（按场景+模型分组，MySQL）")
    @GetMapping("/summary")
    public BaseResponse<List<Map<String, Object>>> summary(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate start,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate end) {
        List<Map<String, Object>> rangeSummary = tokenUsageService.rangeSummary(start, end);
        return BaseResponse.success(ErrorTypeEnum.SUCCESS, rangeSummary);
    }

    @Operation(summary = "调用明细分页")
    @GetMapping("/records")
    public BaseResponse<Page<TokenUsageRecord>> records(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(required = false) String scene,
            @RequestParam(required = false) String model) {
        Page<TokenUsageRecord> pageRecords = tokenUsageService.pageRecords(pageNum, pageSize, scene, model);
        return BaseResponse.success(ErrorTypeEnum.SUCCESS, pageRecords);
    }
}
