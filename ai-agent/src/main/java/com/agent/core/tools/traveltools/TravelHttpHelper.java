package com.agent.core.tools.traveltools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * 旅行技能工具共享的 HTTP 工具：基于 JDK 内置 HttpClient，超时可控，异常统一包装。
 */
@Slf4j
public final class TravelHttpHelper {

    public static final ObjectMapper MAPPER = new ObjectMapper();

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private TravelHttpHelper() {
    }

    /**
     * URL 参数编码
     */
    public static String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    /**
     * 发起 GET 请求并解析为 JsonNode；任何异常返回 null，由调用方降级处理。
     */
    public static JsonNode getJson(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(20))
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                log.warn("[TravelHttp] GET {} 返回非 2xx 状态码: {}", url, response.statusCode());
                return null;
            }
            return MAPPER.readTree(response.body());
        } catch (Exception e) {
            log.warn("[TravelHttp] GET {} 请求失败: {}", url, e.getMessage());
            return null;
        }
    }
}
