package com.agent.core.tools.traveltools;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * 天气查询工具：通过 Open-Meteo 免费接口查询城市当前天气与未来 7 天预报（无需 API Key）。
 * 绑定技能：weather-query
 */
@Slf4j
@Component
public class WeatherQueryTool {

    private static final String GEOCODING_URL = "https://geocoding-api.open-meteo.com/v1/search?name=%s&count=1&language=zh&format=json";
    private static final String FORECAST_URL = "https://api.open-meteo.com/v1/forecast"
            + "?latitude=%s&longitude=%s"
            + "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m"
            + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,wind_speed_10m_max"
            + "&timezone=Asia/Shanghai&forecast_days=7";

    @Tool(description = "查询指定城市的实时天气与未来7天预报，返回温度、天气状况、降水概率和风力。"
            + "参数 city 为城市中文名（如：杭州、上海）；days 为需要的预报天数（1-7，默认3）。"
            + "数据来自 Open-Meteo，无需 API Key。")
    public String weather_query(
            @ToolParam(description = "城市中文名，如：北京、上海、杭州") String city,
            @ToolParam(description = "预报天数 1-7，不传默认 3", required = false) Integer days) {
        log.info("[WeatherQueryTool] 查询天气 city={}, days={}", city, days);
        if (city == null || city.isBlank()) {
            return "查询失败：城市名称不能为空";
        }
        int forecastDays = (days == null || days < 1 || days > 7) ? 3 : days;

        // 1. 地理编码：城市名 → 经纬度
        JsonNode geo = TravelHttpHelper.getJson(String.format(GEOCODING_URL, TravelHttpHelper.encode(city.trim())));
        if (geo == null || !geo.has("results") || geo.get("results").isEmpty()) {
            return "查询失败：未能识别城市「" + city + "」，请确认城市名称是否正确";
        }
        JsonNode location = geo.get("results").get(0);
        double lat = location.get("latitude").asDouble();
        double lon = location.get("longitude").asDouble();
        String resolvedName = location.path("name").asText(city);
        String admin = location.path("admin1").asText("");

        // 2. 查询天气
        JsonNode weather = TravelHttpHelper.getJson(String.format(FORECAST_URL, lat, lon));
        if (weather == null) {
            return "查询失败：天气服务暂时不可用，请稍后重试";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("【").append(resolvedName);
        if (!admin.isBlank() && !admin.equals(resolvedName)) {
            sb.append("（").append(admin).append("）");
        }
        sb.append("天气】\n");

        // 当前天气
        JsonNode current = weather.path("current");
        if (!current.isMissingNode()) {
            int code = current.path("weather_code").asInt(-1);
            sb.append("当前：").append(describeWmo(code));
            sb.append("，气温 ").append(current.path("temperature_2m").asText("--")).append("℃");
            sb.append("，湿度 ").append(current.path("relative_humidity_2m").asText("--")).append("%");
            sb.append("，风速 ").append(current.path("wind_speed_10m").asText("--")).append(" km/h\n");
        }

        // 未来预报
        JsonNode daily = weather.path("daily");
        if (!daily.isMissingNode()) {
            sb.append("\n未来 ").append(forecastDays).append(" 天预报：\n");
            for (int i = 0; i < forecastDays; i++) {
                String date = daily.path("time").path(i).asText("");
                int code = daily.path("weather_code").path(i).asInt(-1);
                String tMax = daily.path("temperature_2m_max").path(i).asText("--");
                String tMin = daily.path("temperature_2m_min").path(i).asText("--");
                String rainProb = daily.path("precipitation_probability_max").path(i).asText("--");
                String windMax = daily.path("wind_speed_10m_max").path(i).asText("--");
                sb.append("- ").append(date)
                        .append(" ").append(describeWmo(code))
                        .append("，").append(tMin).append("~").append(tMax).append("℃")
                        .append("，降水概率 ").append(rainProb).append("%")
                        .append("，最大风速 ").append(windMax).append(" km/h\n");
            }
        }
        return sb.toString();
    }

    /**
     * WMO 天气代码 → 中文描述（Open-Meteo 标准编码）
     */
    private String describeWmo(int code) {
        return switch (code) {
            case 0 -> "晴";
            case 1 -> "大部晴朗";
            case 2 -> "多云";
            case 3 -> "阴";
            case 45, 48 -> "雾";
            case 51, 53, 55 -> "毛毛雨";
            case 56, 57 -> "冻毛毛雨";
            case 61 -> "小雨";
            case 63 -> "中雨";
            case 65 -> "大雨";
            case 66, 67 -> "冻雨";
            case 71 -> "小雪";
            case 73 -> "中雪";
            case 75 -> "大雪";
            case 77 -> "雪粒";
            case 80 -> "小阵雨";
            case 81 -> "阵雨";
            case 82 -> "强阵雨";
            case 85, 86 -> "阵雪";
            case 95 -> "雷阵雨";
            case 96, 99 -> "雷阵雨伴冰雹";
            default -> "未知天气";
        };
    }
}
