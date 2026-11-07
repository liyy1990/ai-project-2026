package com.agent.core.multiagent;

import com.agent.config.CustomMergeStrategy;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.agent.flow.agent.ParallelAgent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Configuration
public class CustomMutiAgent {

     private final DashScopeChatModel chatModel;

     public CustomMutiAgent(DashScopeChatModel chatModel) {
         this.chatModel = chatModel;
     }

    @Bean("custom_agent")
    public ParallelAgent customAgent() {
        ReactAgent agent1 = ReactAgent.builder()
                .name("agent1")
                .model(chatModel)
                .instruction("你是一个专业的天气助手，能够根据用户的位置和时间，提供准确的天气信息。" +
                        "用户会给你一个地址：{input}，你只需要提供准确的天气信息。")
                .outputKey("weather_result")
                .build();

        ReactAgent agent2 = ReactAgent.builder()
                .name("agent2")
                .model(chatModel)
                .instruction("你是一个专业的出行助手，能够根据用户的需求和偏好，推荐合适的出行路线和活动。" +
                        "用户会给你一个需求和偏好：{input}，你只需要推荐合适的出行路线和活动。")
                .outputKey("travel_result")
                .build();

        ReactAgent agent3 = ReactAgent.builder()
                .name("agent3")
                .model(chatModel)
                .instruction("你是一个专业的旅游规划助手，能够根据用户的需求和偏好，推荐合适的景区和活动。" +
                        "用户会给你一个需求和偏好：{input}，你只需要推荐合适的景区和活动。")
                .outputKey("tourism_result")
                .build();


        ParallelAgent customAgent = ParallelAgent.builder()
                .name("parallel_agent")
                .subAgents(List.of(agent1, agent2, agent3))
                // 自定义合并策略
                .mergeStrategy(new CustomMergeStrategy())
                .mergeOutputKey("final_merged_result")
                .build();
        return customAgent;
    }



}
