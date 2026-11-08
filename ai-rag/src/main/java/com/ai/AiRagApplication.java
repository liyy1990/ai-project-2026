package com.ai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableDiscoveryClient
@EnableScheduling
@SpringBootApplication
public class AiRagApplication {

	public static void main(String[] args) {
		SpringApplication.run(AiRagApplication.class, args);
		System.out.println("AiRagApplication started");
		System.out.println("swagger url: http://localhost:8080/swagger-ui/index.html");
	}

}
