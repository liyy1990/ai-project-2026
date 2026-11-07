package com.agent.core.tools.traveltools;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * 酒店搜索工具：当前无免费实时酒店 API，采用诚实降级策略——
 * 返回主流平台的可直接点击搜索链接与选址建议，不编造酒店名称、价格和评分。
 * 绑定技能：hotel-search
 */
@Slf4j
@Component
public class HotelSearchTool {

    @Tool(description = "搜索目的地酒店信息，返回携程/美团/飞猪的酒店搜索直达链接和选址建议。"
            + "city 为目的地城市；keyword 为位置或场景偏好（如：西湖、高铁站、商务、亲子），可不传；"
            + "checkIn/checkOut 为入住和离店日期（格式 yyyy-MM-dd），可不传。"
            + "注意：本工具不返回实时房价，需引导用户点击链接查看实时价格并自行预订。")
    public String hotel_search(
            @ToolParam(description = "目的地城市，如：上海、杭州") String city,
            @ToolParam(description = "位置或场景偏好，如：西湖、虹桥火车站、商务出差、亲子，可不传", required = false) String keyword,
            @ToolParam(description = "入住日期 yyyy-MM-dd，可不传", required = false) String checkIn,
            @ToolParam(description = "离店日期 yyyy-MM-dd，可不传", required = false) String checkOut) {
        log.info("[HotelSearchTool] city={}, keyword={}, checkIn={}, checkOut={}", city, keyword, checkIn, checkOut);
        if (city == null || city.isBlank()) {
            return "酒店搜索失败：目的地城市不能为空";
        }

        // 搜索关键词：城市 + 偏好位置
        String query = city.trim();
        if (keyword != null && !keyword.isBlank()) {
            query = query + " " + keyword.trim();
        }
        String encodedQuery = TravelHttpHelper.encode(query);
        String encodedCity = TravelHttpHelper.encode(city.trim());

        // 各平台酒店搜索链接（query 参数通用，打开即为结果列表页）
        String ctrip = "https://hotels.ctrip.com/hotels/list?countryId=1&city=0&checkin="
                + nz(checkIn) + "&checkout=" + nz(checkOut) + "&keyword=" + encodedQuery;
        String meituan = "https://i.meituan.com/s/" + encodedQuery + "酒店/";
        String fliggy = "https://www.fliggy.com/hotel/search.htm?city=" + encodedCity + "&keyword=" + encodedQuery;
        String amap = "https://www.amap.com/search?query=" + encodedQuery + "酒店";

        StringBuilder sb = new StringBuilder();
        sb.append("【").append(city).append("酒店搜索】");
        if (keyword != null && !keyword.isBlank()) {
            sb.append("（偏好：").append(keyword.trim()).append("）");
        }
        sb.append("\n");
        if (checkIn != null && !checkIn.isBlank()) {
            sb.append("入住：").append(checkIn);
            if (checkOut != null && !checkOut.isBlank()) {
                sb.append("，离店：").append(checkOut);
            }
            sb.append("\n");
        }
        sb.append("\n实时房价与空房需通过以下平台查询（请点击链接查看并自行预订）：\n");
        sb.append("- 携程酒店：").append(ctrip).append("\n");
        sb.append("- 美团酒店：").append(meituan).append("\n");
        sb.append("- 飞猪酒店：").append(fliggy).append("\n");
        sb.append("- 高德地图（看酒店与目的地/地铁站距离）：").append(amap).append("\n");

        sb.append("\n选址建议：\n");
        if (keyword != null && !keyword.isBlank()) {
            sb.append("- 已按「").append(keyword.trim()).append("」筛选，优先选择步行 15 分钟内或地铁直达的酒店\n");
        }
        sb.append("- 商务出行：优先高铁站/市中心地铁口连锁中端酒店（全季、亚朵、汉庭优佳等）\n");
        sb.append("- 旅游出行：优先景区附近但避开正门口（贵且吵），地铁 2-3 站范围内性价比更高\n");
        sb.append("- 筛选要点：近期评价（近3个月）、距地铁站距离、是否含早、免费取消政策\n");
        sb.append("- 价格参考：同一平台多日期比价，连住 2 晚以上常有折扣");

        return sb.toString();
    }

    private String nz(String s) {
        return (s == null || s.isBlank()) ? "" : s.trim();
    }
}
