package com.finance.config;

import com.alibaba.cloud.ai.graph.checkpoint.BaseCheckpointSaver;
import com.alibaba.cloud.ai.graph.checkpoint.savers.MemorySaver;
import com.alibaba.cloud.ai.graph.checkpoint.savers.redis.RedisSaver;
import lombok.extern.slf4j.Slf4j;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;
import org.redisson.config.SingleServerConfig;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * CheckpointSaver 配置
 * <p>
 * 手动创建 RedissonClient 并基于 RedisSaver 持久化金融 Agent 记忆。
 * Redis 不可用时自动降级为 MemorySaver，保证应用正常启动。
 */
@Slf4j
@Configuration
public class RedisSaverConfig implements DisposableBean {

    @Value("${spring.data.redis.host:localhost}")
    private String redisHost;

    @Value("${spring.data.redis.port:6379}")
    private int redisPort;

    @Value("${spring.data.redis.password:}")
    private String redisPassword;

    private RedissonClient redissonClient;

    @Bean
    public RedissonClient redissonClientForCheckpoint() {
        // 触发 checkpointSaver() 初始化（Spring 保证 @Bean 方法在同一 CGLIB 代理中调用时只执行一次）
        checkpointSaver();
        return redissonClient;
    }

    @Bean
    public BaseCheckpointSaver checkpointSaver() {
        try {
            Config config = new Config();
            SingleServerConfig singleServer = config.useSingleServer()
                    .setAddress("redis://" + redisHost + ":" + redisPort)
                    .setTimeout(5000);
            if (redisPassword != null && !redisPassword.isBlank()) {
                singleServer.setPassword(redisPassword);
            }
            this.redissonClient = Redisson.create(config);

            // 连接测试
            redissonClient.getBucket("finance:agent:health_check").set("ok");
            redissonClient.getBucket("finance:agent:health_check").delete();

            log.info("[ai-finance] Redis 连接成功，使用 RedisSaver 持久化金融 Agent 记忆");
            return RedisSaver.builder().redisson(redissonClient).build();
        } catch (Exception e) {
            log.warn("[ai-finance] Redis 不可用，降级使用 MemorySaver: {}", e.getMessage());
            this.redissonClient = null;
            return new MemorySaver();
        }
    }

    @Override
    public void destroy() {
        if (redissonClient != null && !redissonClient.isShuttingDown()) {
            redissonClient.shutdown();
            log.info("[ai-finance] RedissonClient 已关闭");
        }
    }
}
