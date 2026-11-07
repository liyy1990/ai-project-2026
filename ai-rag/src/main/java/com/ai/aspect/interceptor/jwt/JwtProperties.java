package com.ai.aspect.interceptor.jwt;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "ai.jwt")
public class JwtProperties {

    /**
     * 管理端生成jwt令牌相关配置
     */
    private String secretKey;
    private long expirationTime;
    private String tokenName;

}
