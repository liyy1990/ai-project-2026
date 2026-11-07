package com.finance.core.tools;

import com.finance.entity.FinanceProduct;
import com.finance.mapper.FinanceProductMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 金融产品信息查询工具（金融 Function Calling）
 */
@Slf4j
@Component
public class ProductInfoQueryTool {

    @Autowired
    private FinanceProductMapper productMapper;

    @Tool(name = "query_product_info", description = "查询金融产品的详细信息，包括利率、期限、风险等级等")
    public Map<String, Object> queryProductInfo(
            @ToolParam(description = "产品名称（模糊匹配）") String productName) {
        log.info("[ai-finance][ProductInfoQueryTool] 查询产品 productName={}", productName);

        Map<String, Object> result = new HashMap<>();
        try {
            List<FinanceProduct> products = productMapper.selectList(null);
            List<Map<String, Object>> matched = products.stream()
                    .filter(p -> productName == null || productName.isBlank()
                            || (p.getProductName() != null && p.getProductName().contains(productName)))
                    .map(p -> {
                        Map<String, Object> m = new HashMap<>();
                        m.put("id", p.getId());
                        m.put("productName", p.getProductName());
                        m.put("rate", p.getRate());
                        m.put("period", p.getPeriod());
                        m.put("riskLevel", p.getRiskLevel());
                        m.put("description", p.getDescription());
                        return m;
                    })
                    .collect(Collectors.toList());
            result.put("total", matched.size());
            result.put("products", matched);
        } catch (Exception e) {
            // MVP：表还没建时返回 mock 数据
            log.warn("[ai-finance][ProductInfoQueryTool] DB 查询失败，返回 mock: {}", e.getMessage());
            result.put("total", 2);
            result.put("products", List.of(
                    Map.of("productName", "稳利宝", "rate", 4.2, "period", 12, "riskLevel", "LOW", "description", "稳健型理财产品"),
                    Map.of("productName", "优享贷", "rate", 6.8, "period", 24, "riskLevel", "MEDIUM", "description", "消费分期贷款")
            ));
        }
        return result;
    }
}
