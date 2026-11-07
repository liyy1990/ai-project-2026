package com.finance.core.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * 额度查询工具（金融 Function Calling）
 * MVP：OkHttp mock 返回固定额度 50000；后续接真实金融微服务 API
 */
@Slf4j
@Component
public class CreditQuotaTool {

    @Tool(name = "query_credit_quota", description = "查询用户的金融授信额度信息")
    public Map<String, Object> queryCreditQuota(
            @ToolParam(description = "身份证号") String idCard,
            @ToolParam(description = "产品名称") String productName) {
        log.info("[ai-finance][CreditQuotaTool] 查询额度 idCard={} productName={}", idCard, productName);

        // MVP mock：固定返回 50000
        Map<String, Object> result = new HashMap<>();
        result.put("idCard", idCard);
        result.put("productName", productName);
        result.put("totalQuota", new BigDecimal("50000.00"));
        result.put("usedQuota", new BigDecimal("12000.00"));
        result.put("availableQuota", new BigDecimal("38000.00"));
        result.put("status", "ACTIVE");
        result.put("expireDate", "2027-12-31");
        return result;
    }
}
