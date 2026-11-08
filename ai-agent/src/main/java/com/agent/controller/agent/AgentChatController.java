package com.agent.controller.agent;

import com.agent.common.constant.ApplicationConstant;
import com.agent.common.utils.HookUtils;
import com.agent.service.AiRagUpstreamService;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.hook.modelcalllimit.ModelCallLimitHook;
import com.alibaba.cloud.ai.graph.agent.hook.summarization.SummarizationHook;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.SimpleLoggerAdvisor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Slf4j
@RestController
@RequestMapping(ApplicationConstant.API_VERSION + "/agentChat")
@Tag(name = "ChatController", description = "聊天会话接口")
public class AgentChatController {
    private final DashScopeChatModel chatModel;
    private final HookUtils hookUtils;
    private final AiRagUpstreamService aiRagUpstreamService;
    private final String SYSTEM_PROMPT = """
            你是一个智能AI助手，可以根据用户的问题进行聊天。
            你只能回答中文。
            """;

    public AgentChatController(DashScopeChatModel chatModel, HookUtils hookUtils, AiRagUpstreamService aiRagUpstreamService) {
        this.chatModel = chatModel;
        this.hookUtils = hookUtils;
        this.aiRagUpstreamService = aiRagUpstreamService;
    }

    @PostMapping("/chat")
    @Operation(summary = "聊天",description = "根据用户问题进行聊天")
    public String chat(@RequestParam("userQuestion") String userQuestion,
                       @RequestParam("threadId") String threadId) {
        // 热门词实时统计
        aiRagUpstreamService.accumulateHotWords(userQuestion, "AGENT");
        // 创建消息压缩 Hook
        SummarizationHook summarizationHook = hookUtils.summarizationHook(chatModel);
        // 使用消息压缩 Hook 创建 ReactAgent
        ReactAgent agent = ReactAgent.builder()
                .name("ai_agent")
                .model(chatModel)
                .saver(new MemorySaver())
                .systemPrompt(SYSTEM_PROMPT)
                .chatClient(ChatClient.builder(chatModel).
                        defaultAdvisors(SimpleLoggerAdvisor.builder().build())
                        .build())
                // 设置消息压缩 Hook，以及模型调用次数限制 Hook
                .hooks(summarizationHook, ModelCallLimitHook.builder().runLimit(5).build())
                .build();
        ;
        try {
            AssistantMessage mes = agent.call(userQuestion, RunnableConfig.builder().threadId(threadId).build());
            return mes.getText();
        } catch (GraphRunnerException e) {
            log.error("聊天失败，threadId：{}，userQuestion：{}",threadId,userQuestion,e);
            return "系统繁忙，请稍后重试！";
        }

    }



}
