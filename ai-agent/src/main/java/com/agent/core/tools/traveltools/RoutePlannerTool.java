package com.agent.core.tools.traveltools;

import com.fasterxml.jackson.databind.JsonNode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 路线规划工具：优先调用高德 REST API 返回精确的驾车/公交路线数据；
 * 未配置 AMAP_KEY 时降级为路线指引与官方查询链接（不编造数据）。
 * 绑定技能：route-planner
 */
@Slf4j
@Component
public class RoutePlannerTool {

    private static final String A_MAP_GEO_URL = "https://restapi.amap.com/v3/geocode/geo?address=%s&key=%s";
    private static final String A_MAP_DRIVING_URL = "https://restapi.amap.com/v3/direction/driving?origin=%s&destination=%s&key=%s";
    private static final String A_MAP_TRANSIT_URL = "https://restapi.amap.com/v3/direction/transit/integrated?origin=%s&destination=%s&city=%s&cityd=%s&key=%s";

    private final String amapKey;

    public RoutePlannerTool(@Value("${amap.key:${AMAP_API_KEY:${AMAP_KEY:}}}") String amapKey) {
        // 配置优先，环境变量兜底（AMAP_API_KEY / AMAP_KEY 均可）
        this.amapKey = (amapKey != null && !amapKey.isBlank()) ? amapKey
                : System.getenv().getOrDefault("AMAP_API_KEY", System.getenv().getOrDefault("AMAP_KEY", ""));
    }

    @Tool(description = "规划两个地点之间的出行路线，返回距离、耗时、费用和路线建议。"
            + "origin 为出发地点（城市名或具体地址），destination 为目的地，"
            + "mode 为出行方式：driving=自驾（默认）、transit=公共交通（含高铁/大巴）。"
            + "配置高德 Key 时返回精确数据，否则返回官方查询链接与通用建议。")
    public String route_plan(
            @ToolParam(description = "出发地点，如：北京、北京市朝阳区XX路") String origin,
            @ToolParam(description = "目的地，如：上海、杭州西湖") String destination,
            @ToolParam(description = "出行方式：driving（自驾，默认）或 transit（公共交通）", required = false) String mode) {
        log.info("[RoutePlannerTool] 规划路线 {} -> {}, mode={}", origin, destination, mode);
        if (origin == null || origin.isBlank() || destination == null || destination.isBlank()) {
            return "路线规划失败：出发地和目的地均不能为空";
        }
        String travelMode = (mode == null || mode.isBlank()) ? "driving" : mode.trim().toLowerCase();

        if (amapKey == null || amapKey.isBlank()) {
            return degradedResult(origin, destination, travelMode);
        }

        // 1. 起终点地理编码
        String originLocation = geocode(origin);
        String destLocation = geocode(destination);
        if (originLocation == null || destLocation == null) {
            return "路线规划失败：无法解析地点（" + (originLocation == null ? origin : destination) + "），请使用更明确的城市名或地址";
        }

        try {
            if ("transit".equals(travelMode)) {
                return queryTransit(origin, destination, originLocation, destLocation);
            }
            return queryDriving(origin, destination, originLocation, destLocation);
        } catch (Exception e) {
            log.warn("[RoutePlannerTool] 高德 API 调用异常，降级处理: {}", e.getMessage());
            return degradedResult(origin, destination, travelMode);
        }
    }

    /**
     * 高德地理编码，返回 "经度,纬度"（GCJ-02），失败返回 null
     */
    private String geocode(String address) {
        JsonNode resp = TravelHttpHelper.getJson(String.format(A_MAP_GEO_URL, TravelHttpHelper.encode(address), amapKey));
        if (resp == null || !"1".equals(resp.path("status").asText())) {
            return null;
        }
        JsonNode geocodes = resp.path("geocodes");
        if (geocodes.isMissingNode() || geocodes.isEmpty()) {
            return null;
        }
        return geocodes.get(0).path("location").asText(null);
    }

    /**
     * 驾车路线
     */
    private String queryDriving(String origin, String destination, String originLoc, String destLoc) {
        JsonNode resp = TravelHttpHelper.getJson(String.format(A_MAP_DRIVING_URL, originLoc, destLoc, amapKey));
        if (resp == null || !"1".equals(resp.path("status").asText())) {
            String info = resp != null ? resp.path("info").asText("未知错误") : "网络错误";
            return "路线规划失败：高德驾车路线服务异常（" + info + "），可稍后重试";
        }
        JsonNode paths = resp.path("route").path("paths");
        if (paths.isMissingNode() || paths.isEmpty()) {
            return "未查询到 " + origin + " 到 " + destination + " 的驾车路线（跨城远距离请尝试 transit 公共交通方式）";
        }
        JsonNode path = paths.get(0);
        long distanceM = path.path("distance").asLong(0);
        long durationS = path.path("duration").asLong(0);
        String tolls = path.path("tolls").asText("0");
        String strategy = path.path("strategy").asText("");

        StringBuilder sb = new StringBuilder();
        sb.append("【自驾路线】").append(origin).append(" → ").append(destination).append("\n");
        sb.append("- 距离：").append(distanceM / 1000).append(" 公里\n");
        sb.append("- 预计耗时：").append(formatDuration(durationS)).append("\n");
        sb.append("- 高速过路费：约 ").append(tolls).append(" 元\n");
        if (!strategy.isBlank()) {
            sb.append("- 推荐策略：").append(strategy).append("\n");
        }
        sb.append("- 参考油费：约 ").append(Math.round(distanceM / 1000.0 * 0.6)).append(" 元（按 0.6 元/公里估算）\n");
        sb.append("- 导航链接：https://uri.amap.com/navigation?from=")
                .append(originLoc).append(",").append(TravelHttpHelper.encode(origin))
                .append("&to=").append(destLoc).append(",").append(TravelHttpHelper.encode(destination))
                .append("&mode=car&policy=1&src=ai-agent&coordinate=gaode");
        return sb.toString();
    }

    /**
     * 公共交通路线（跨城公交/高铁方案）
     */
    private String queryTransit(String origin, String destination, String originLoc, String destLoc) {
        String originCity = extractAdcode(origin);
        String destCity = extractAdcode(destination);
        JsonNode resp = TravelHttpHelper.getJson(String.format(A_MAP_TRANSIT_URL,
                originLoc, destLoc, TravelHttpHelper.encode(originCity), TravelHttpHelper.encode(destCity), amapKey));
        if (resp == null || !"1".equals(resp.path("status").asText())) {
            return degradedResult(origin, destination, "transit");
        }
        JsonNode transits = resp.path("route").path("transits");
        if (transits.isMissingNode() || transits.isEmpty()) {
            return "未查询到 " + origin + " 到 " + destination + " 的公共交通方案，建议在 12306 或携程查询高铁/航班";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("【公共交通方案】").append(origin).append(" → ").append(destination).append("\n");
        int count = Math.min(3, transits.size());
        for (int i = 0; i < count; i++) {
            JsonNode transit = transits.get(i);
            long durationS = transit.path("duration").asLong(0);
            String cost = transit.path("cost").asText("");
            long walkingM = transit.path("walking_distance").asLong(0);
            int segments = transit.path("segments").size();
            sb.append("方案").append(i + 1).append("：")
                    .append("耗时 ").append(formatDuration(durationS));
            if (!cost.isBlank() && !"0".equals(cost)) {
                sb.append("，费用约 ").append(cost).append(" 元");
            }
            sb.append("，换乘 ").append(Math.max(0, segments - 1)).append(" 次");
            if (walkingM > 0) {
                sb.append("，步行 ").append(walkingM).append(" 米");
            }
            sb.append("\n");
        }
        sb.append("提示：跨城出行请以 12306（高铁）/ 携程（机票）实时班次为准：https://www.12306.cn");
        return sb.toString();
    }

    private String extractAdcode(String address) {
        JsonNode resp = TravelHttpHelper.getJson(String.format(A_MAP_GEO_URL, TravelHttpHelper.encode(address), amapKey));
        if (resp != null && "1".equals(resp.path("status").asText()) && !resp.path("geocodes").isEmpty()) {
            String adcode = resp.get("geocodes").get(0).path("adcode").asText("");
            return adcode.isBlank() ? address : adcode;
        }
        return address;
    }

    /**
     * 无 Key 降级：不返回编造的距离/耗时，只给可信的查询入口与通用建议
     */
    private String degradedResult(String origin, String destination, String mode) {
        StringBuilder sb = new StringBuilder();
        sb.append("【路线规划（降级模式：未配置高德 API Key，无法获取实时数据）】\n");
        sb.append(origin).append(" → ").append(destination).append("\n\n");
        if ("transit".equals(mode)) {
            sb.append("公共交通查询入口：\n");
            sb.append("- 高铁/动车（12306）：https://www.12306.cn\n");
            sb.append("- 机票/汽车票（携程）：https://www.ctrip.com\n");
            sb.append("- 市内公交（高德）：https://www.amap.com\n");
        } else {
            sb.append("自驾查询入口（含实时距离、耗时、过路费）：\n");
            sb.append("- 高德路线规划：https://www.amap.com/dir?from%5Bname%5D=")
                    .append(TravelHttpHelper.encode(origin))
                    .append("&to%5Bname%5D=").append(TravelHttpHelper.encode(destination))
                    .append("&type=drive\n");
            sb.append("- 百度地图：https://map.baidu.com\n");
        }
        sb.append("\n说明：配置环境变量 AMAP_KEY 后可获取精确的距离/耗时/费用数据。");
        return sb.toString();
    }

    private String formatDuration(long seconds) {
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        return (hours > 0 ? hours + " 小时 " : "") + minutes + " 分钟";
    }
}
