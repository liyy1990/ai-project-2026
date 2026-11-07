package com.finance.core.loan.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Mock 征信报告查询工具
 *
 * <p>输入身份证号 → 模拟查询外部征信系统，返回：信用分 / 历史逾期次数 / 总负债 / 查询次数。</p>
 *
 * <p><b>待办</b>：后续接入真实征信 API（百行征信 / 朴道征信 / 银联征信等），
 * 保持方法签名不变，替换内部实现即可。接口鉴权、请求限流、重试策略需按接入方规范补充。</p>
 */
@Slf4j
@Component
public class CreditReportTool {

    /** 真实征信 API 待接入标记 */
    private static final boolean USE_REAL_API = false;

    @Tool(name = "CreditReportTool", description = "查询借款人征信报告（信用分、逾期记录、负债情况）。输入身份证号。")
    public Map<String, Object> queryCreditReport(
            @ToolParam(description = "借款人身份证号（18位）") String idCard,
            @ToolParam(description = "借款人姓名") String name) {
        log.info("[CreditReport] 查询 idCard={} name={}", mask(idCard), name);

        if (USE_REAL_API) {
            // TODO 调用真实征信 API，走 OkHttp / RestTemplate + 签名鉴权 + 超时重试
            return Map.of("error", "真实征信 API 待接入（USE_REAL_API=true 后需补充调用链）");
        }

        // Mock 数据：基于身份证号 hash 生成稳定可复现的结果
        int seed = Math.abs((idCard + name).hashCode());
        int creditScore = 550 + (seed % 300); // 550-850
        int overdueCount = seed % 5;           // 0-4
        int totalLiability = (seed % 20) * 5000; // 0-95000
        int queryCount = seed % 15;            // 0-14
        String riskLevel = creditScore >= 750 ? "低" : creditScore >= 650 ? "中" : "高";

        return Map.of(
                "idCard", mask(idCard),
                "name", name,
                "creditScore", creditScore,
                "overdueCount", overdueCount,
                "totalLiability", totalLiability,
                "recentQueryCount", queryCount,
                "riskLevel", riskLevel,
                "reportTime", java.time.LocalDateTime.now().toString(),
                "dataSource", "Mock（待接入真实征信 API）"
        );
    }

    private String mask(String idCard) {
        if (idCard == null || idCard.length() < 8) return "******";
        return idCard.substring(0, 4) + "**********" + idCard.substring(idCard.length() - 4);
    }
}
