package com.finance.service.upstream;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 调 ai-rag 上游接口（敏感词检测）。
 * <p>
 * 通过 RestTemplate + JwtForwardInterceptor 转发 JWT；
 * 开发期 ai-rag 未启动时自动降级为空列表，让主流程继续。
 */
@Slf4j
@Service
public class AiRagUpstreamService {

    @Autowired
    private RestTemplate restTemplate;

    @Value("${finance.upstream.rag.base-url:http://localhost:8080}")
    private String ragBaseUrl;

    /**
     * 检测敏感词。
     *
     * @return 命中的敏感词列表；上游异常时返回空列表让主流程继续
     */
    @SuppressWarnings("unchecked")
    public List<String> checkSensitiveWords(String text) {
        if (text == null || text.isBlank()) {
            return new ArrayList<>();
        }
        try {
            ResponseEntity<Map> resp = restTemplate.postForEntity(
                    ragBaseUrl + "/api/v1/sensitiveWords/check",
                    Map.of("text", text),
                    Map.class);

            if (resp.getBody() != null && resp.getBody().get("data") != null) {
                Object data = resp.getBody().get("data");
                if (data instanceof List) {
                    return (List<String>) data;
                }
            }
        } catch (Exception e) {
            log.warn("[ai-finance] 调 ai-rag 敏感词接口失败，降级为本地跳过: {}", e.getMessage());
        }
        return new ArrayList<>();
    }

    /**
     * 调用 ai-rag 热门词累加接口（失败不影响主流程）。
     *
     * @param message      用户提问
     * @param businessType 业务类型（FINANCE_RAG / FINANCE_AGENT）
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
            log.warn("[ai-finance] 调 ai-rag 热门词累加接口失败，忽略: {}", e.getMessage());
        }
    }
}
