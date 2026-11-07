package com.finance.core.loan.tools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 小额贷审批决策工具（高风险，触发 HITL）
 *
 * <p>Agent 综合征信 / 反欺诈 / 工商 / 风控规则 等多维度结果后，
 * 调用本工具生成最终审批决策（额度 + 利率 + 结论）。</p>
 *
 * <p><b>设计要点</b>：额度 > 20 万 / 利率 > 年化 24% 时，
 * {@link com.finance.core.react.harness.HitlApprovalInterceptor} 会拦截并触发 HITL 人工审批。</p>
 *
 * <p><b>待办</b>：后续把额度/利率计算替换为真实风控评分卡模型（AHP / Logistic Regression / XGBoost），
 * 当前为基于传入综合得分的简单阈值计算。</p>
 */
@Slf4j
@Component
public class LoanApprovalDecisionTool {

    @Tool(name = "LoanApprovalDecisionTool", description = "综合多维度风险评估，生成小额贷审批决策（额度、利率、结论、风险提示）。")
    public Map<String, Object> generateApproval(
            @ToolParam(description = "综合风险得分 0-100（越高越好）") int compositeScore,
            @ToolParam(description = "欺诈分 0-99（越高越危险）") int fraudScore,
            @ToolParam(description = "目标金额（元）") long requestedAmount,
            @ToolParam(description = "借款期限（月）") int termMonths,
            @ToolParam(description = "附加风险因子描述（选填）") List<String> riskFactors) {

        log.info("[LoanApproval] score={} fraud={} amount={} term={}",
                compositeScore, fraudScore, requestedAmount, termMonths);

        Map<String, Object> result = new LinkedHashMap<>();

        // 1. 欺诈分硬拒
        if (fraudScore >= 60) {
            result.put("decision", "REJECT");
            result.put("reason", "反欺诈评分过高（" + fraudScore + "），命中高风险特征，直接拒绝");
            result.put("suggestedAmount", 0);
            result.put("suggestedRate", 0);
            return result;
        }

        // 2. 综合得分 → 建议额度
        long suggestedAmount;
        double annualRate;
        String grade;
        if (compositeScore >= 80) {
            grade = "A";
            suggestedAmount = Math.min(requestedAmount, 500_000L);
            annualRate = 0.06;
        } else if (compositeScore >= 65) {
            grade = "B";
            suggestedAmount = Math.min(requestedAmount, 300_000L);
            annualRate = 0.12;
        } else if (compositeScore >= 50) {
            grade = "C";
            suggestedAmount = Math.min(requestedAmount, 150_000L);
            annualRate = 0.18;
        } else {
            grade = "D";
            suggestedAmount = Math.min(requestedAmount, 50_000L);
            annualRate = 0.24;
        }

        // 3. HITL 候选（高额度 / 高利率）
        boolean needHitl = suggestedAmount > 200_000L || annualRate >= 0.24;

        result.put("decision", suggestedAmount < requestedAmount * 0.5 ? "REJECT_WITH_COUNTER" : "APPROVE");
        result.put("grade", grade);
        result.put("suggestedAmount", suggestedAmount);
        result.put("annualRate", annualRate);
        result.put("monthlyPayment", Math.round(suggestedAmount / termMonths * (1 + annualRate / 12)));
        result.put("termMonths", termMonths);
        result.put("requestedAmount", requestedAmount);
        result.put("needHitl", needHitl);
        result.put("reason", grade + " 级综合评分");
        if (riskFactors != null && !riskFactors.isEmpty()) {
            result.put("riskFactors", riskFactors);
        }
        return result;
    }
}
