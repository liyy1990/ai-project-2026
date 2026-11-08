package com.finance.controller.agent;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.Builder;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.modelcalllimit.ModelCallLimitHook;
import com.alibaba.cloud.ai.graph.agent.hook.summarization.SummarizationHook;
import com.alibaba.cloud.ai.graph.checkpoint.BaseCheckpointSaver;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import com.finance.aspect.FinanceLoggerRecord;
import com.finance.core.tools.CreditQuotaTool;
import com.finance.service.upstream.AiRagUpstreamService;
import com.finance.core.tools.ProductInfoQueryTool;
import com.finance.core.tools.RiskRuleValidateTool;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.ToolDefinition;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * 金融 ReAct Agent 接口
 * 利用 @Tool 注解的 Spring Bean 自动注册 Function Calling；
 * RedisSaver 持久化对话记忆；SummarizationHook 压缩历史；ModelCallLimitHook 防死循环；
 * 通过 MCP Client 挂载 ai-agent MCP Server 的远程工具（文件/SQL/出行/天气）。
 */
@Slf4j
@RestController
@RequestMapping("/finance/v1/agent")
@Tag(name = "FinanceAgentController", description = "金融 ReAct Agent 对话")
public class FinanceAgentController {

    private static final String SYSTEM_PROMPT = """
            你是金融业务 AI 助手。你可以通过工具帮用户：
            - 查询金融授信额度
            - 校验金融风控规则
            - 查询金融产品信息
            - 通过 MCP 远程工具：查看服务器文件、查询数据库表结构与只读查询、酒店与天气查询、出行路线规划

            遇到不确定的问题请主动调用工具查询，不要自行猜测答案。
            回答使用中文。
            """;

    private final DashScopeChatModel chatModel;
    private final BaseCheckpointSaver checkpointSaver;
    private final CreditQuotaTool creditQuotaTool;
    private final RiskRuleValidateTool riskRuleValidateTool;
    private final ProductInfoQueryTool productInfoQueryTool;
    private final AiRagUpstreamService aiRagUpstreamService;
    /** ai-agent MCP Server 远程工具（MCP Client 未启用时为 null，Agent 退化为本地工具） */
    private final ToolCallbackProvider mcpToolCallbackProvider;

    public FinanceAgentController(DashScopeChatModel chatModel,
                                  BaseCheckpointSaver checkpointSaver,
                                  CreditQuotaTool creditQuotaTool,
                                  RiskRuleValidateTool riskRuleValidateTool,
                                  ProductInfoQueryTool productInfoQueryTool,
                                  AiRagUpstreamService aiRagUpstreamService,
                                  ObjectProvider<ToolCallbackProvider> mcpToolCallbackProvider) {
        this.chatModel = chatModel;
        this.checkpointSaver = checkpointSaver;
        this.creditQuotaTool = creditQuotaTool;
        this.riskRuleValidateTool = riskRuleValidateTool;
        this.productInfoQueryTool = productInfoQueryTool;
        this.aiRagUpstreamService = aiRagUpstreamService;
        this.mcpToolCallbackProvider = mcpToolCallbackProvider.getIfAvailable();
        if (this.mcpToolCallbackProvider != null) {
            String mcpToolNames = Arrays.stream(this.mcpToolCallbackProvider.getToolCallbacks())
                    .map(ToolCallback::getToolDefinition)
                    .map(ToolDefinition::name)
                    .collect(Collectors.joining(", "));
            log.info("[ai-finance][Agent] 已挂载 ai-agent MCP 远程工具（{} 个）：{}",
                    this.mcpToolCallbackProvider.getToolCallbacks().length, mcpToolNames);
        } else {
            log.warn("[ai-finance][Agent] 未发现 MCP ToolCallbackProvider，Agent 仅使用本地工具");
        }
    }

    @Operation(summary = "Agent 对话", description = "金融 ReAct Agent 同步对话，支持 Function Calling")
    @PostMapping("/chat")
    @FinanceLoggerRecord(action = "ReAct Agent 对话", agentName = "FinanceAgent")
    public String chat(@RequestParam("userQuestion") String userQuestion,
                       @RequestParam(value = "threadId", required = false, defaultValue = "default") String threadId) {

        log.info("[ai-finance][Agent] threadId={}, userQuestion={}", threadId, userQuestion);

        // 热门词实时统计
        aiRagUpstreamService.accumulateHotWords(userQuestion, "FINANCE_AGENT");

        // 构造 ReactAgent：methodTools 注入 @Component 工具 Bean，由框架自动推导 ToolDefinition
        Builder builder = ReactAgent.builder()
                .name("FinanceAgent")
                .model(chatModel)
                .saver(checkpointSaver)
                .systemPrompt(SYSTEM_PROMPT)
                .hooks(
                        SummarizationHook.builder()
                                .model(chatModel)
                                .maxTokensBeforeSummary(1024)
                                .messagesToKeep(10)
                                .keepFirstUserMessage(true)
                                .build(),
                        ModelCallLimitHook.builder().runLimit(8).build()
                )
                .methodTools(creditQuotaTool, riskRuleValidateTool, productInfoQueryTool);
        // 挂载 ai-agent MCP 远程工具（文件/SQL/出行/天气），与本地金融工具共存
        if (mcpToolCallbackProvider != null) {
            builder.toolCallbackProviders(mcpToolCallbackProvider);
        }
        ReactAgent agent = builder.build();

        try {
            AssistantMessage message = agent.call(
                    userQuestion,
                    RunnableConfig.builder().threadId(threadId).build());
            return message.getText();
        } catch (GraphRunnerException e) {
            log.error("[ai-finance][Agent] 执行失败，threadId={}, question={}", threadId, userQuestion, e);
            return "抱歉，Agent 执行出现异常：" + e.getMessage();
        } catch (Exception e) {
            log.error("[ai-finance][Agent] 未知异常", e);
            return "系统繁忙，请稍后重试！";
        }
    }

    @Operation(summary = "HITL 审批", description = "人机协同审批（MVP：记录请求，后续迭代接入真实 Checkpoint resume）")
    @PostMapping("/hitl/approve")
    @FinanceLoggerRecord(action = "HITL 审批", agentName = "FinanceAgent")
    public String hitlApprove(@RequestParam("threadId") String threadId,
                              @RequestParam(value = "approved", defaultValue = "true") boolean approved,
                              @RequestParam(value = "reason", required = false) String reason) {
        log.info("[ai-finance][HITL] threadId={}, approved={}, reason={}", threadId, approved, reason);
        // TODO: 后续接入 Checkpoint resume —— checkpointSaver 读取 → 人工审批决策 → agent.resume()
        return "HITL 审批已记录（MVP 占位）：threadId=" + threadId + "，approved=" + approved + "，reason=" + reason;
    }
}
