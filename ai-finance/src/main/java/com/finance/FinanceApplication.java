package com.finance;

import org.mybatis.spring.annotation.MapperScan;
import org.redisson.spring.starter.RedissonAutoConfigurationV2;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@EnableDiscoveryClient
@MapperScan("com.finance.**.mapper")
@SpringBootApplication(exclude = {RedissonAutoConfigurationV2.class})
public class FinanceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FinanceApplication.class, args);
        System.out.println("FinanceApplication started on port 8082");
        System.out.println("swagger url: http://localhost:8082/swagger-ui/index.html");
    }
}
