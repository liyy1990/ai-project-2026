package com.agent.controller.token.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

/**
 * Token 计量配置：分模型费率表（单位：元 / 1K tokens）
 * 配置示例见 application.yml 的 agent.token.pricing
 */
@Data
@Component
@ConfigurationProperties(prefix = "agent.token")
public class TokenPricingProperties {

    /** 总开关：false 时装饰器直接透传，不做任何记录 */
    private boolean enabled = true;

    /** 模型费率表，key=模型名；未命中的模型走 defaultRate */
    private Map<String, Rate> pricing = new HashMap<>();

    /** 未配置模型的兜底费率 */
    private Rate defaultRate = new Rate();

    @Data
    public static class Rate {
        /** 输入单价（元 / 1K tokens） */
        private BigDecimal input = BigDecimal.ZERO;
        /** 输出单价（元 / 1K tokens） */
        private BigDecimal output = BigDecimal.ZERO;
    }
}
