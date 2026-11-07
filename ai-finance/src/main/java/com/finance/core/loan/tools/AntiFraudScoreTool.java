package com.finance.core.loan.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Mock 反欺诈评分工具
 *
 * <p>输入身份证 + 手机号 → 模拟风控引擎输出：欺诈分 / 风险标签 / 决策建议。</p>
 *
 * <p><b>待办</b>：后续接入真实反欺诈引擎（同盾科技 / 新颜科技 / 数美科技 / 自建风控模型），
 * 保持方法签名不变，内部实现替换为真实 API 调用。</p>
 */
@Slf4j
@Component
public class AntiFraudScoreTool {

    private static final boolean USE_REAL_API = false;

    @Tool(name = "AntiFraudScoreTool", description = "查询借款人反欺诈评分（欺诈分、风险标签）。输入身份证号和手机号。")
    public Map<String, Object> queryAntiFraudScore(
            @ToolParam(description = "借款人身份证号") String idCard,
            @ToolParam(description = "借款人手机号") String mobile,
            @ToolParam(description = "申请人 IP 地址（选填）") String ip) {
        log.info("[AntiFraud] idCard={} mobile={} ip={}", mask(idCard), maskMobile(mobile), ip);

        if (USE_REAL_API) {
            // TODO 调用真实风控引擎 API
            return Map.of("error", "真实风控 API 待接入");
        }

        int seed = Math.abs((idCard + mobile + ip).hashCode());
        int fraudScore = seed % 100; // 0-99，越高越危险
        List<String> tags = new ArrayList<>();
        if (fraudScore > 70) tags.add("设备指纹异常");
        if (fraudScore > 50) tags.add("手机号多头借贷");
        if (fraudScore > 40) tags.add("IP 归属地与身份证不符");
        if (tags.isEmpty()) tags.add("未命中已知欺诈标签");

        String decision = fraudScore < 30 ? "通过" : fraudScore < 60 ? "人工复核" : "拒绝";

        return Map.of(
                "idCard", mask(idCard),
                "mobile", maskMobile(mobile),
                "fraudScore", fraudScore,
                "riskTags", tags,
                "decision", decision,
                "queryTime", java.time.LocalDateTime.now().toString(),
                "dataSource", "Mock（待接入真实风控引擎）"
        );
    }

    private String mask(String s) {
        if (s == null || s.length() < 8) return "******";
        return s.substring(0, 4) + "**********" + s.substring(s.length() - 4);
    }
    private String maskMobile(String m) {
        if (m == null || m.length() < 7) return "******";
        return m.substring(0, 3) + "****" + m.substring(m.length() - 4);
    }
}
