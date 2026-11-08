package com.agent.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

/**
 * 调 ai-rag 上游接口（热门词累加）。
 */
@Slf4j
@Service
public class AiRagUpstreamService {

    @Autowired
    private RestTemplate restTemplate;

    @Value("${agent.upstream.rag.base-url:http://localhost:8080}")
    private String ragBaseUrl;

    /**
     * 调用 ai-rag 热门词累加接口（失败不影响主流程）。
     */
    public void accumulateHotWords(String message, String businessType) {
        if (message == null || message.isBlank()) {
            return;
        }
        try {
            // 用 URI 变量让 RestTemplate 自动编码，避免手动 URLEncoder 导致双重编码
            String url = ragBaseUrl + "/api/v1/hotWord/accumulate?message={message}&businessType={businessType}";
            restTemplate.postForEntity(url, null, String.class, message, businessType);
        } catch (Exception e) {
            log.warn("[ai-agent] 调 ai-rag 热门词累加接口失败，忽略: {}", e.getMessage());
        }
    }
}
