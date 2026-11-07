package com.finance.core.loan.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Mock 工商信息查询工具
 *
 * <p>输入营业执照号 / 企业名 → 模拟查询企业工商档案。
 * 主要用于对公小额贷（企业经营贷）的借款人主体核验。</p>
 *
 * <p><b>待办</b>：后续接入真实工商 API（企查查 / 启信宝 / 天眼查 / 国家企业信用信息公示系统）。</p>
 */
@Slf4j
@Component
public class BusinessInfoTool {

    @Tool(name = "BusinessInfoTool", description = "查询企业工商档案（状态、注册资本、法人、变更历史）。输入营业执照号或企业名。")
    public Map<String, Object> queryBusinessInfo(
            @ToolParam(description = "企业统一社会信用代码/营业执照号") String licenseNo,
            @ToolParam(description = "企业名称（选填）") String companyName) {
        log.info("[BusinessInfo] licenseNo={} companyName={}", licenseNo, companyName);

        int seed = Math.abs((licenseNo + companyName).hashCode());
        String status = seed % 10 == 0 ? "吊销" : seed % 10 == 1 ? "注销" : "存续";
        long capital = (seed % 500) * 10000; // 注册资本
        boolean hasRisk = seed % 10 < 2; // 20% 概率命中经营异常

        return Map.of(
                "licenseNo", licenseNo == null ? "" : maskLicense(licenseNo),
                "companyName", companyName == null ? "Mock 科技有限公司" : companyName,
                "legalPerson", "张三",
                "registeredCapital", capital + " 元",
                "status", status,
                "hasRiskWarning", hasRisk,
                "riskDetail", hasRisk ? "2023-05 被列入经营异常名录" : "无",
                "establishDate", "2020-01-15",
                "queryTime", java.time.LocalDateTime.now().toString(),
                "dataSource", "Mock（待接入真实工商 API）"
        );
    }

    private String maskLicense(String s) {
        if (s == null) return "";
        if (s.length() <= 8) return s;
        return s.substring(0, 4) + "***" + s.substring(s.length() - 4);
    }
}
