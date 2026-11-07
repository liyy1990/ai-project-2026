package com.finance.core.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * 规则校验工具（金融 Function Calling）
 * MVP：本地 switch-case 规则引擎；后续接 Drools
 */
@Slf4j
@Component
public class RiskRuleValidateTool {

    @Tool(name = "validate_risk_rule", description = "校验交易是否符合金融合规规则")
    public Map<String, Object> validateRiskRule(
            @ToolParam(description = "交易金额") BigDecimal amount,
            @ToolParam(description = "交易类型：LOAN/REPAYMENT/TRANSFER") String txType,
            @ToolParam(description = "交易地区代码") String region) {
        log.info("[ai-finance][RiskRuleValidateTool] 校验规则 amount={} txType={} region={}", amount, txType, region);

        Map<String, Object> result = new HashMap<>();
        result.put("amount", amount);
        result.put("txType", txType);
        result.put("region", region);

        // 规则 1：单笔超过 30000 触发人工审批
        if (amount != null && amount.compareTo(new BigDecimal("30000")) > 0) {
            result.put("approved", false);
            result.put("riskLevel", "MEDIUM");
            result.put("hitRule", "单笔金额超限，需人工审批");
            return result;
        }

        // 规则 2：境内（CN）默认通过
        result.put("approved", true);
        result.put("riskLevel", "LOW");
        result.put("hitRule", "无");
        return result;
    }
}
