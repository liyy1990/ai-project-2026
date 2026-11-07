package com.finance.core.react.harness;

import lombok.extern.slf4j.Slf4j;

import java.util.Set;

/**
 * 高风险操作 HITL 拦截 —— 文章 3.2 节
 *
 * <p>针对数据库写入、数据删除、邮件发送、订单提交、资源变更、高危接口调用等
 * 不可逆/高风险操作，管道主动拦截请求，生成 {@link HitlRequest} 暂停 ReAct 循环，
 * 推送人工审批节点。仅当审批通过后才会继续执行。</p>
 *
 * <p><b>当前实现</b>：基于工具名白名单标记高风险工具 + 参数级别规则。
 * 后续可扩展为动态权限校验（当前用户角色 × 工具级别）。</p>
 */
@Slf4j
public class HitlApprovalInterceptor {

    /** 高风险工具名（写入类、删除类、审批类） */
    private final Set<String> highRiskTools;
    /** 高风险参数 key（如 amount、limit 等），配合工具名触发更细粒度拦截 */
    private final Set<String> highRiskParamKeys;

    public HitlApprovalInterceptor(Set<String> highRiskTools, Set<String> highRiskParamKeys) {
        this.highRiskTools = highRiskTools == null ? Set.of() : highRiskTools;
        this.highRiskParamKeys = highRiskParamKeys == null ? Set.of() : highRiskParamKeys;
    }

    /**
     * @return null 表示放行；非 null 表示需要人工审批
     */
    public HitlRequest intercept(String toolName, java.util.Map<String, Object> args) {
        boolean isHighRisk = highRiskTools.contains(toolName);
        if (!isHighRisk) {
            for (String key : args.keySet()) {
                if (highRiskParamKeys.contains(key)) {
                    isHighRisk = true;
                    break;
                }
            }
        }
        if (!isHighRisk) return null;

        log.warn("[HITL] 拦截高风险工具调用: {} args={}，生成审批请求", toolName, args);
        return HitlRequest.builder()
                .toolName(toolName)
                .args(args)
                .reason("高风险操作需要人工审批")
                .required(highRiskTools.contains(toolName) ? "tool_level" : "param_level")
                .build();
    }

    @lombok.Data
    @lombok.Builder
    public static class HitlRequest {
        private String toolName;
        private java.util.Map<String, Object> args;
        /** 拦截原因描述 */
        private String reason;
        /** tool_level / param_level */
        private String required;
    }
}
