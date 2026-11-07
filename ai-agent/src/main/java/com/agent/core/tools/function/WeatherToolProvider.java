package com.agent.core.tools.function;

import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.function.FunctionToolCallback;

public class WeatherToolProvider implements ToolCallbackProvider {
    @Override
    public ToolCallback[] getToolCallbacks() {
        // 根据当前用户的角色。。  有权限的 tool 读取。 返回动态数组
        return new ToolCallback[]{
                FunctionToolCallback.builder("getWeather", new WeatherFunction())
                        .description("获取指定城市的天气信息")
                        .inputType(WeatherFunction.WeatherInput.class)
                        .build(),
                // 方法工具 ..
        };
    }
}
