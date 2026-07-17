package com.kbai.agent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

/**
 * AI Agent 服务
 */
@SpringBootApplication(scanBasePackages = {"com.kbai.agent", "com.kbai.common"})
@EnableDiscoveryClient
public class KbAgentServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(KbAgentServiceApplication.class, args);
    }
}
