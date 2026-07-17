package com.kbai.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * 知识库问答助手 - API 网关
 */
@SpringBootApplication
@EnableDiscoveryClient
public class KbGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(KbGatewayApplication.class, args);
    }
}
