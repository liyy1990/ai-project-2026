package com.agent.core.tools.function;

import com.agent.common.constant.ApplicationConstant;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.tools.ToolContextConstants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ToolContext;

import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Slf4j
public class WeatherFunction implements BiFunction<WeatherFunction.WeatherInput, ToolContext, String> {


    @Override
    public String apply(WeatherInput weatherInput, ToolContext toolContext) {
        // 1. 获取城市信息
        String location = weatherInput.location();

        // 2. 从 ToolContext 中获取完整的上下文信息
        Map<String, Object> contextMap = toolContext.getContext();

        // 3. 从 Map 中提取 threadId
        String threadId = (String) contextMap.get("thread_id");

        // 4. 获取其他配置信息，
        RunnableConfig runnableConfig = (RunnableConfig) toolContext.getContext().get(ToolContextConstants.AGENT_CONFIG_CONTEXT_KEY);
        Optional<Object> userName = runnableConfig.metadata(ApplicationConstant.USER_NAME);
        String userNameStr = userName.map(Object::toString).orElse("unknown");

        log.info("userName: {}", userNameStr);
        log.info("threadId: {}", threadId);
        // 调用天气API获取天气信息
        String weatherInfo = "当前天气信息:" + location + "，晴，30摄氏度";
        return weatherInfo;
    }


    public record WeatherInput(String location) {}

}
