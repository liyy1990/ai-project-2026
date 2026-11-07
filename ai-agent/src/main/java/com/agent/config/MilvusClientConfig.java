package com.agent.config;

import io.milvus.client.MilvusServiceClient;
import io.milvus.param.ConnectParam;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Milvus 客户端配置
 *
 * <p>ai-agent 未启用 {@code MilvusVectorStoreAutoConfiguration}（见 AiAgentApplication 的 exclude），
 * 这里统一创建 Milvus SDK 客户端 Bean，供需要按主键读取向量分块的业务复用。</p>
 */
@Slf4j
@Configuration
public class MilvusClientConfig {

    @Bean(destroyMethod = "close")
    public MilvusServiceClient milvusServiceClient(
            @Value("${spring.ai.vectorstore.milvus.client.host:localhost}") String host,
            @Value("${spring.ai.vectorstore.milvus.client.port:19530}") int port,
            @Value("${spring.ai.vectorstore.milvus.client.username:}") String username,
            @Value("${spring.ai.vectorstore.milvus.client.password:}") String password,
            @Value("${spring.ai.vectorstore.milvus.databaseName:default}") String databaseName) {
        ConnectParam.Builder builder = ConnectParam.newBuilder()
                .withHost(host)
                .withPort(port)
                .withDatabaseName(databaseName);
        // 仅当配置了用户名/密码时才启用鉴权（无密码场景不调用 withAuthorization）
        if (username != null && !username.isBlank() && password != null) {
            builder.withAuthorization(username, password);
        }
        MilvusServiceClient client = new MilvusServiceClient(builder.build());
        log.info("[Milvus] 客户端已初始化 {}:{} database={} auth={}", host, port, databaseName,
                (username != null && !username.isBlank()) ? "on" : "off");
        return client;
    }
}
