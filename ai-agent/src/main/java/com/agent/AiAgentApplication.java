package com.agent;

import org.mybatis.spring.annotation.MapperScan;
import org.redisson.spring.starter.RedissonAutoConfigurationV2;
import org.springframework.ai.vectorstore.milvus.autoconfigure.MilvusVectorStoreAutoConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@EnableDiscoveryClient
@MapperScan("com.agent.**.mapper")
@SpringBootApplication(exclude = { RedissonAutoConfigurationV2.class, MilvusVectorStoreAutoConfiguration.class })
public class AiAgentApplication {

	public static void main(String[] args) {
		SpringApplication.run(AiAgentApplication.class, args);
		System.out.println("AiAgentApplication started");
		System.out.println("swagger url: http://localhost:8081/swagger-ui/index.html");
	}

}
