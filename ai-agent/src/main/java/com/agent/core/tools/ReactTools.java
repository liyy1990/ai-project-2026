package com.agent.core.tools;

import com.agent.core.tools.function.WeatherFunction;
import com.agent.core.tools.function.WeatherMethodTool;
import com.agent.core.tools.function.WeatherToolProvider;
import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatModel;
import com.alibaba.cloud.ai.graph.agent.AgentTool;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import org.springframework.ai.tool.function.FunctionToolCallback;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Configuration
public class ReactTools {

    /**
     * 绑定reactAgent
     * @param chatModel
     * @return
     */
    @Bean("get_weather")
    public ReactAgent agentFunctionToolCallback(DashScopeChatModel chatModel) {
        // 定义 Agent 可以调用的外部工具
        FunctionToolCallback weatherTool = FunctionToolCallback
                .builder("get_weather", new WeatherFunction()) // 工具名称
                .description("获取天气信息") // 工具描述 告诉大模型当前tool方法是用来干嘛的
                .inputType(WeatherFunction.WeatherInput.class) // 输入参数类型
                .build();

        //构建 ReAct 智能体
        ReactAgent agent = ReactAgent.builder()
                .name("FunctionToolCallback")// Agent 名称
                .tools(weatherTool)
                .model(chatModel)  //设置 Agent 的推理引擎
                .saver(new MemorySaver()) // 配置状态保存器
                .build();
        // 使用 thread_id 作为 对话上下文的id
        return agent;
    }

    /**
     * 方法工具
     * 工具逻辑组织在类中	代码组织清晰、易于维护	需要创建工具类
     * @param chatModel
     * @return
     */
    @Bean("method_tool")
    public ReactAgent agentMethodTool(DashScopeChatModel chatModel) {
        ReactAgent reactAgent = ReactAgent.builder()
                .name("MethodTool")
                .model(chatModel)
                .methodTools(new WeatherMethodTool())
                .saver(new MemorySaver())
                .build();
        return reactAgent;
    }

    /**
     * 工具提供者
     * 动态提供工具	灵活、支持运行时决策	需要实现接口
     * @param chatModel
     * @return
     */
    @Bean("toolCallbackProvider")
    public ReactAgent agentToolCallbackProvider(DashScopeChatModel chatModel) {

        // 配置 check pointer
        ReactAgent reactAgent = ReactAgent.builder()
                .name("ToolCallbackProvider")
                .model(chatModel)
                .toolCallbackProviders(new WeatherToolProvider())
                .saver(new MemorySaver())
                .build();
        return reactAgent;
    }

    @Bean
    public ReactAgent agentTools(DashScopeChatModel chatModel) {
        // 创建写作Agent
        ReactAgent writerAgent = ReactAgent.builder()
                .name("writer_agent")
                .model(chatModel)
                .description("专门负责创作文章和内容生成")  // 接收String
                //.inputType() 接收参数
                .build();

        // 创建翻译Agent
        ReactAgent translatorAgent = ReactAgent.builder()
                .name("translator_agent")
                .model(chatModel)
                .description("专门负责文本翻译工作")
                .instruction("你是一个专业翻译，能够准确翻译多种语言。")
                .build();

        // 创建总结Agent
        ReactAgent summarizerAgent = ReactAgent.builder()
                .name("summarizer_agent")
                .model(chatModel)
                .description("专门负责内容总结和提炼")
                .instruction("你是一个内容总结专家，擅长提炼关键信息。")
                .build();

        // 创建主Agent，集成多个工具
        ReactAgent multiToolAgent = ReactAgent.builder()
                .name("multi_tool_coordinator")
                .model(chatModel)
                .instruction("你可以访问多个专业工具：写作、翻译和总结。" +
                        "根据用户需求选择合适的工具来完成任务。")
                .tools(
                        AgentTool.getFunctionToolCallback(writerAgent),
                        AgentTool.getFunctionToolCallback(translatorAgent),
                        AgentTool.getFunctionToolCallback(summarizerAgent)
                )
                .build();
        return multiToolAgent;
    }













}
