package com.agent.config;

import com.alibaba.cloud.ai.graph.agent.hook.pii.PIIDetectionHook;
import com.alibaba.cloud.ai.graph.agent.hook.pii.PIIDetectors;
import com.alibaba.cloud.ai.graph.agent.hook.pii.PIIType;
import com.alibaba.cloud.ai.graph.agent.hook.pii.RedactionStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * @Author LiYuanYuan
 * @Description: Agent Hook 配置
 * @Version 1.0
 */
@Configuration
public class AgentHookConfig {

    /**
     * 手机号 + 身份证号 合并检测 Hook。
     *
     * @return 合并后的手机号/身份证号 PII 检测 Hook
     */
    @Bean("phone_idcard_pii_hook")
    public PIIDetectionHook phoneIdCardPiiHook() {
        return PIIDetectionHook.builder()
                // 脱敏策略：MASK（部分掩码），手机号 138****1234、身份证 110***********1234
                .strategy(RedactionStrategy.MASK)
                // PII 类型：CUSTOM（自定义正则，PIIType 枚举无 PHONE/ID_CARD 细分值）
                .piiType(PIIType.CUSTOM)
                // 组合正则：手机号(1[3-9]开头11位) | 身份证号(18位，末位可为X)
                // 注意：Java 字符串中正则元字符需转义，\b \d 写为 \\b \\d
                .detector(PIIDetectors.regexDetector(
                        "PHONE_OR_IDCARD",
                        "(\\b1[3-9]\\d{9}\\b)|(\\b\\d{17}[\\dXx]\\b)"))
                // 同时检测用户输入和工具返回结果
                .applyToInput(true)
                .applyToToolResults(true)
                .build();
    }

    /**
     * 邮箱检测 Hook
     *
     * @return 邮箱 PII 检测 Hook
     */
    @Bean("email_pii_hook")
    public PIIDetectionHook emailPiiHook() {
        return PIIDetectionHook.builder()
                .piiType(PIIType.EMAIL)
                .strategy(RedactionStrategy.BLOCK) // 包含邮箱直接拦截
                .applyToInput(true)
                .applyToToolResults(true)
                .build();
    }

}
