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
}
