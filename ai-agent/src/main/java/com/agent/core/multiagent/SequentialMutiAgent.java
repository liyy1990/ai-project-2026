package com.agent.core.multiagent;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.SequentialAgent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 顺序行执行多个 agent
 * @Version 1.0
 */
@Slf4j
@Configuration
public class SequentialMutiAgent {

    private final DashScopeChatModel chatModel;

    public SequentialMutiAgent(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Bean("sequential_agent")
    public SequentialAgent sequentialAgent() {
        ReactAgent writerAgent = ReactAgent.builder()
                .name("writer_agent")
                .model(chatModel)
                .returnReasoningContents(true) // 开启返回推理内容, 默认关闭
                .description("专业写作Agent")
                .instruction("你是一个专业金融市场调研员，擅长调研金融市场相关问题：{input}。" +
                        "请生成一片金融市场调研报告")
                .outputKey("article")
                .build();

        ReactAgent reviewerAgent = ReactAgent.builder()
                .name("reviewer_agent")
                .model(chatModel)
                .returnReasoningContents(true) // 开启返回推理内容, 默认关闭
                .description("专业评审Agent")
                .instruction("你是一个专业的金融市场分析师，擅长对金融市场相关文章进行分析和评论： {article}" +
                        "最终只返回修改后的文章，不要包含任何评论信息。")
                .outputKey("reviewed_article")
                .build();

        SequentialAgent financialAgent = SequentialAgent.builder()
                .name("sequential_agent")
                .description("根据用户问题，生成一篇专业的金融市场报告")
                .subAgents(List.of(writerAgent, reviewerAgent))
                .build();

        return financialAgent;
    }


}
