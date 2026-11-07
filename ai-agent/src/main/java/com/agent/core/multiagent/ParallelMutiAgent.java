package com.agent.core.multiagent;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.ParallelAgent;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: 并行执行多个专业化Agent，能够根据用户的需求和偏好，推荐合适的天气、出行路线和景区。
 * * @Version 1.0
 */
@Configuration
public class ParallelMutiAgent {

    private final DashScopeChatModel chatModel;

    public ParallelMutiAgent(DashScopeChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Bean("parallel_agent")
    public ParallelAgent parallelAgent() {
        // 创建多个专业化Agent
        //天气Agent
        ReactAgent weatherAgent = ReactAgent.builder()
                .name("weather_agent")
                .model(chatModel)
                .description("你是一个专业的天气助手")
                .instruction("能够根据用户的位置和时间，提供准确的天气信息。" +
                        "用户会给你一个地址：{input}，你只需要提供准确的天气信息。")
                .outputKey("weather_result")
                .build();

        //酒店预定Agent
        ReactAgent hotelAgent = ReactAgent.builder()
                .name("hotel_agent")
                .model(chatModel)
                .description("你是一个专业的酒店预定助手")
                .instruction("能够根据用户的需求和偏好，推荐合适的酒店。" +
                        "用户会给你一个需求和偏好：{input}，你只需要推荐合适的酒店。")
                .outputKey("hotel_result")
                .build();

        //景区搜索Agent
        ReactAgent scenicAgent = ReactAgent.builder()
                .name("scenic_agent")
                .model(chatModel)
                .description("你是一个专业的景区搜索助手")
                .instruction("能够根据用户的需求和偏好，推荐合适的景区。" +
                        "用户会给你一个需求和偏好：{input}，你只需要推荐合适的景区。")
                .outputKey("scenic_result")
                .build();

        // 创建并行Agent
        ParallelAgent parallelAgent = ParallelAgent.builder()
                .name("parallel_agent")
                .description("你是一个专业的旅游规划助手，擅长对旅游进行规划和组织。" +
                        "根据子任务的内容进行总结，并根据总结结果，推荐合适的天气、酒店和景区。" +
                        "对用户的回复内容要简洁易懂")
                .mergeOutputKey("parallel_result")
                .subAgents(List.of(weatherAgent, hotelAgent, scenicAgent))
                .mergeStrategy(new ParallelAgent.DefaultMergeStrategy())
                .saver(new MemorySaver())
                .maxConcurrency(3)
                .build();
        return parallelAgent;
    }

}

