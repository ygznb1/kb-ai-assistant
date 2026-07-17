package com.kbai.service;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 知识库服务
 */
@SpringBootApplication(scanBasePackages = {"com.kbai.service", "com.kbai.common"})
@EnableDiscoveryClient
@EnableFeignClients(basePackages = "com.kbai.service")
@MapperScan("com.kbai.service.mapper")
@EnableAsync
public class KbServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(KbServiceApplication.class, args);
    }
}
