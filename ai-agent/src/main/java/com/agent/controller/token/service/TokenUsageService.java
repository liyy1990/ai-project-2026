package com.agent.controller.token.service;

import com.agent.common.enums.RedisEnums;
import com.agent.common.utils.RedisService;
import com.agent.pojo.entity.TokenUsageRecord;
import com.agent.mapper.TokenUsageRecordMapper;
import com.agent.controller.token.properties.TokenPricingProperties;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * Token 计量服务：
 * 1. record()  每次模型调用后记录明细（MySQL）+ 当日实时累计（Redis Hash）
 * 2. 查询接口  供看板/报表使用（SQL 下沉至 TokenUsageRecordMapper.xml）
 * 记录过程中的任何异常只打日志，绝不影响业务调用链路
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TokenUsageService {

    private static final String TODAY = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));

    private final TokenUsageRecordMapper recordMapper;
    private final TokenPricingProperties pricingProperties;
    private final RedisService redisService;

    /**
     * 记录一次模型调用的用量（计量 + 计价 + 归因）
     * @param scene 场景名称
     * @param threadId 线程 ID
     * @param model 模型名称
     * @param promptTokens 输入 Token 数量
     * @param completionTokens 输出 Token 数量
     */
    public void record(String scene, String threadId, String model,
                       Integer promptTokens, Integer completionTokens) {
        try {
            if (promptTokens == null && completionTokens == null) {
                return;
            }
            int prompt = promptTokens == null ? 0 : promptTokens;
            int completion = completionTokens == null ? 0 : completionTokens;
            BigDecimal cost = calcCost(model, prompt, completion);
            // 1) MySQL 明细（长期留存，供聚合报表）
            TokenUsageRecord record = new TokenUsageRecord();
            record.setScene(scene);
            record.setThreadId(threadId);
            record.setModel(model);
            record.setPromptTokens(prompt);
            record.setCompletionTokens(completion);
            record.setTotalTokens(prompt + completion);
            record.setCost(cost);
            record.setCreateTime(LocalDateTime.now());
            recordMapper.insert(record);
            log.debug("[token] 明细已入库 scene={} model={} prompt={} completion={} cost={}",
                    scene, model, prompt, completion, cost);
            // 2) Redis 当日实时累计（看板秒级刷新，7 天过期）
            String dayKey = RedisEnums.TOKEN_USAGE_KEY.getCode() + ":" + TODAY;
            String modelName = model == null ? "unknown" : model;
            redisService.hIncrement(dayKey, modelName + ":prompt", prompt);
            redisService.hIncrement(dayKey, modelName + ":completion", completion);
            redisService.hIncrement(dayKey, modelName + ":calls", 1);
            // 成本以 micro 元累加，避免浮点误差
            redisService.hIncrement(dayKey, modelName + ":cost", cost.movePointRight(6).longValue());
            redisService.expire(dayKey,RedisEnums.TOKEN_USAGE_KEY.getTtl());

        } catch (Exception e) {
            log.warn("[token] 用量记录失败（不影响业务）: {}", e.getMessage());
        }
    }

    /**
     * 计算模型调用的用量成本（元）
     * @param model 模型名称
     * @param prompt 输入 Token 数量
     * @param completion 输出 Token 数量
     * @return 成本（元）
     */
    private BigDecimal calcCost(String model, int prompt, int completion) {
        Map<String, TokenPricingProperties.Rate> pricing = pricingProperties.getPricing();
        TokenPricingProperties.Rate rate = (model != null && pricing.containsKey(model))
                ? pricing.get(model) : pricingProperties.getDefaultRate();
        BigDecimal thousand = new BigDecimal("1000");
        return rate.getInput().multiply(BigDecimal.valueOf(prompt)).divide(thousand, 8, RoundingMode.HALF_UP)
                .add(rate.getOutput().multiply(BigDecimal.valueOf(completion)).divide(thousand, 8, RoundingMode.HALF_UP))
                .setScale(6, RoundingMode.HALF_UP);
    }

    /**
     * 获取当日实时累计
     * @return 模型名 -> 输入 Token 数量、输出 Token 数量、调用次数、成本（微元）
     */
    public Map<Object, Object> todaySummary() {
        String dayKey = RedisEnums.TOKEN_USAGE_KEY.getCode() + ":" + TODAY;
        return redisService.hGetAll(dayKey);
    }

    /**
     * 获取区间明细
     */
    public Page<TokenUsageRecord> pageRecords(int pageNum, int pageSize, String scene, String model) {
        Page<TokenUsageRecord> page = new Page<>(pageNum, pageSize);
        recordMapper.selectUsagePage(page, scene, model);
        return page;
    }

    /**
     * 获取区间汇总（按 模型+场景 分组）
     * @param start 开始时间（包含）
     * @param end 结束时间（不包含）
     * @return 汇总结果
     */
    public List<Map<String, Object>> rangeSummary(LocalDate start, LocalDate end) {
        return recordMapper.selectRangeSummary(start.atStartOfDay(), end.plusDays(1).atStartOfDay());
    }
}
