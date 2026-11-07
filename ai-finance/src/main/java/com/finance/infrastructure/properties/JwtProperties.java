package com.finance.infrastructure.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT 配置（复用 ai-rag / ai-agent 同一密钥，配置前缀 ai.jwt 一致）
 */
@Data
@Component
@ConfigurationProperties(prefix = "ai.jwt")
public class JwtProperties {
    /** 密钥 */
    private String secretKey = "change-me-in-prod";
    /** 请求头名称 */
    private String tokenName = "Authorization";
    /** 过期时间（秒） */
    private Long expireTime = 86400L;
}
