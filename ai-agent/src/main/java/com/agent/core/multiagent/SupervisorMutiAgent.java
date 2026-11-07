package com.agent.core.multiagent;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.SequentialAgent;
import com.alibaba.cloud.ai.graph.exception.GraphRunnerException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;


import java.util.List;
import java.util.Optional;

/**
 * @Author LiYuanYuan
 * @Description: 内容处理监督者，根据前序Agent的输出决定翻译或评审
 * @Version 1.0
 */
@Slf4j
@Configuration
public class SupervisorMutiAgent {
    private final DashScopeChatModel chatModel;

    public SupervisorMutiAgent(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Bean("supervisor_agent")
    public SequentialAgent supervisorAgent() {
        ReactAgent articleWriterAgent = ReactAgent.builder()
                .name("article_writer")
                .model(chatModel)
                .description("专业写作Agent，负责创作文章")
                .instruction("你是一个知名的作家，擅长写作和创作。请根据用户的提问进行回答：{input}。")
                .outputKey("article_content")
                .build();

        ReactAgent translatorAgent = ReactAgent.builder()
                .name("translator_agent")
                .model(chatModel)
                .description("擅长将文章翻译成各种语言")
                .instruction("你是一个专业的翻译家，能够准确地将文章翻译成目标语言。待翻译文章： {article_content}。")
                .outputKey("translator_output")
                .build();

    // 创建SequentialAgent，SupervisorAgent作为子Agent
    SequentialAgent sequentialAgent = SequentialAgent.builder()
            .name("content_processing_workflow")
            .description("内容处理工作流：先写文章，然后根据文章内容决定翻译或评审")
            .subAgents(List.of(articleWriterAgent, translatorAgent))
            .build();
        try {
            Optional<OverAllState> result = sequentialAgent.invoke("帮我写一篇关于春天的短文，然后翻译成英文");
        } catch (GraphRunnerException e) {
            throw new RuntimeException(e);
        }
        return sequentialAgent;
    }

}
