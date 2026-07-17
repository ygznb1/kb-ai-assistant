package com.kbai.gateway.config;

import lombok.Data;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.discovery.DiscoveryClient;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Knife4j 网关聚合配置：
 * Spring Cloud Gateway 2025.0.0 (WebFlux) 下 knife4j-gateway-spring-boot-starter
 * 的自动聚合端点未注册，这里手动提供 Knife4j UI 所需的全部端点。
 */
@Configuration
@RestController
public class Knife4jGatewayConfig {

    private final DiscoveryClient discoveryClient;

    public Knife4jGatewayConfig(DiscoveryClient discoveryClient) {
        this.discoveryClient = discoveryClient;
    }

    /**
     * Knife4j UI 4.x 通过该端点发现所有下游服务的 OpenAPI 文档地址。
     */
    @GetMapping("/swagger-resources")
    public List<SwaggerResource> swaggerResources() {
        return buildResources();
    }

    /**
     * SpringDoc / Knife4j UI 4.x 初始化时请求该端点获取服务列表。
     * 返回格式需符合 SpringDoc swagger-config 规范。
     */
    @GetMapping("/v3/api-docs/swagger-config")
    public Map<String, Object> swaggerConfig() {
        Map<String, Object> config = new HashMap<>();
        config.put("configUrl", "/v3/api-docs/swagger-config");
        List<Map<String, String>> urls = new ArrayList<>();
        for (SwaggerResource res : buildResources()) {
            Map<String, String> entry = new HashMap<>();
            entry.put("name", res.getName());
            entry.put("url", res.getUrl());
            urls.add(entry);
        }
        config.put("urls", urls);
        return config;
    }

    /**
     * 从 Nacos 发现下游服务，构建 SwaggerResource 列表
     */
    private List<SwaggerResource> buildResources() {
        List<SwaggerResource> resources = new ArrayList<>();
        List<String> services = discoveryClient.getServices();
        for (String service : services) {
            List<ServiceInstance> instances = discoveryClient.getInstances(service);
            if (instances.isEmpty()) {
                continue;
            }
            if ("kb-gateway".equals(service)) {
                continue;
            }
            SwaggerResource resource = new SwaggerResource();
            resource.setName(service);
            resource.setLocation("/" + service + "/v3/api-docs");
            resource.setUrl("/" + service + "/v3/api-docs");
            resource.setSwaggerVersion("3.0");
            resources.add(resource);
        }
        return resources;
    }

    @Data
    public static class SwaggerResource {
        private String name;
        private String location;
        private String url;
        private String swaggerVersion;
    }
}
