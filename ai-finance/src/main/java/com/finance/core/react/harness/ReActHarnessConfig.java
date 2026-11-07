package com.finance.core.react.harness;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.checkpoint.BaseCheckpointSaver;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.core.loan.tools.AntiFraudScoreTool;
import com.finance.core.loan.tools.BusinessInfoTool;
import com.finance.core.loan.tools.CreditReportTool;
import com.finance.core.loan.tools.LoanApprovalDecisionTool;
import com.finance.core.tools.CreditQuotaTool;
import com.finance.core.tools.ProductInfoQueryTool;
import com.finance.core.tools.RiskRuleValidateTool;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.support.ToolCallbacks;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/**
 * ReAct Harness 装配配置
 *
 * <p>把状态机引擎 + 熔断 + 上下文治理 + 工具管道 + HITL + Checkpoint 串起来，
 * 并将 {@link ReActEngine} 对外暴露为可复用 Bean。</p>
 */
@Slf4j
@Configuration
public class ReActHarnessConfig {

    /** 高风险工具（写/删/审批类）：触发 HITL */
    private static final Set<String> HIGH_RISK_TOOLS = Set.of(
            "LoanApprovalDecisionTool", "贷款审批决策"
    );
    /** 高风险参数 key（触发 HITL 的参数级规则） */
    private static final Set<String> HIGH_RISK_PARAM_KEYS = Set.of("amount", "额度", "限额");

    @Bean
    public CircuitBreaker reactCircuitBreaker() {
        return new CircuitBreaker(
                /*maxIterations=*/ 12,
                /*globalTimeout=*/ Duration.ofMinutes(5),
                /*stuckThreshold=*/ 3
        );
    }

    @Bean
    public ContextWindowManager reactContextWindow(DashScopeChatModel chatModel) {
        return new ContextWindowManager(
                /*keepRecentRounds=*/ 6,
                /*summarizeAfterRounds=*/ 12,
                chatModel // 主模型兼任摘要模型（可独立替换）
        );
    }

    @Bean
    public HitlApprovalInterceptor hitlApprovalInterceptor() {
        return new HitlApprovalInterceptor(HIGH_RISK_TOOLS, HIGH_RISK_PARAM_KEYS);
    }

    @Bean
    public ToolExecutionPipeline toolExecutionPipeline() {
        // 参数白名单（空 = 不做参数名级别校验，由 LLM 工具定义约束）
        Map<String, Set<String>> whitelist = Map.of();
        // 工具独立超时（默认 10s，审批类工具给 30s）
        Map<String, Duration> timeouts = Map.of(
                "LoanApprovalDecisionTool", Duration.ofSeconds(30)
        );
        // 高频工具 QPS 限流（单机滑窗，分布式需换 Redis）
        Map<String, Integer> qps = Map.of(
                "CreditReportTool", 20,
                "AntiFraudScoreTool", 20
        );
        return new ToolExecutionPipeline(whitelist, timeouts, qps, 2000);
    }

    @Bean
    public ReActCheckpointService reactCheckpointService(BaseCheckpointSaver saver) {
        return new ReActCheckpointService(saver);
    }

    @Bean
    public ReActEngine reactEngine(DashScopeChatModel chatModel,
                                   ToolExecutionPipeline pipeline,
                                   HitlApprovalInterceptor hitlInterceptor,
                                   ContextWindowManager contextManager,
                                   CircuitBreaker breaker,
                                   ReActCheckpointService checkpointService,
                                   ReActEventBus eventBus,
                                   // 7 个 Mock 工具 Bean（@Component + @Tool 注解）
                                   CreditReportTool creditReportTool,
                                   AntiFraudScoreTool antiFraudScoreTool,
                                   BusinessInfoTool businessInfoTool,
                                   LoanApprovalDecisionTool loanApprovalDecisionTool,
                                   ProductInfoQueryTool productInfoQueryTool,
                                   RiskRuleValidateTool riskRuleValidateTool,
                                   CreditQuotaTool creditQuotaTool,
                                   // MCP 远程工具（可选，连接 ai-agent MCP Server 时注入）
                                   ObjectProvider<ToolCallbackProvider> mcpToolCallbackProvider) {

        // 手动用 ToolCallbacks.from() 把 @Tool 组件 Bean 转成 ToolCallback
        List<ToolCallback> allCallbacks = new ArrayList<>();
        allCallbacks.addAll(Arrays.asList(ToolCallbacks.from(creditReportTool)));
        allCallbacks.addAll(Arrays.asList(ToolCallbacks.from(antiFraudScoreTool)));
        allCallbacks.addAll(Arrays.asList(ToolCallbacks.from(businessInfoTool)));
        allCallbacks.addAll(Arrays.asList(ToolCallbacks.from(loanApprovalDecisionTool)));
        allCallbacks.addAll(Arrays.asList(ToolCallbacks.from(productInfoQueryTool)));
        allCallbacks.addAll(Arrays.asList(ToolCallbacks.from(riskRuleValidateTool)));
        allCallbacks.addAll(Arrays.asList(ToolCallbacks.from(creditQuotaTool)));

        // MCP 远程工具（若启用）
        ToolCallbackProvider mcp = mcpToolCallbackProvider.getIfAvailable();
        if (mcp != null) {
            allCallbacks.addAll(Arrays.asList(mcp.getToolCallbacks()));
            log.info("[ReActHarness] 已挂载 MCP 远程工具 {} 个", mcp.getToolCallbacks().length);
        } else {
            log.info("[ReActHarness] MCP ToolCallbackProvider 未启用，仅本地工具");
        }

        log.info("[ReActHarness] ReActEngine 初始化完成，共注册工具 {} 个: [{}]",
                allCallbacks.size(),
                allCallbacks.stream()
                        .map(cb -> cb.getToolDefinition().name())
                        .collect(Collectors.joining(", ")));

        // EventEmitter 统一走 ReActEventBus（SSE / 审计 / OTel 订阅）
        return new ReActEngine(chatModel, allCallbacks, pipeline, hitlInterceptor,
                contextManager, breaker, checkpointService, eventBus::emit);
    }
}
