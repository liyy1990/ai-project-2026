package com.agent.core.tools.function;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * @Author LiYuanYuan
 * @Description: TODO
 * @Version 1.0
 */
@Component
public class WeatherMethodTool {
    record WeatherInput(@ToolParam(description = "地区") String location) {

    }

    @Tool(description = "查询天气")
    public String getWeather(WeatherInput input) {
        return input.location + "晴，25度";
    }
}
