package com.kbai.agent.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / OpenAPI3 接口文档配置（kb-agent-service AI 智能体服务）
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI agentServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("AI 智能体服务 API")
                        .description("kb-agent-service 提供 Agentic RAG 对话、SSE 流式输出、多智能体路由、知识入库与向量删除等接口")
                        .version("1.0.0")
                        .contact(new Contact().name("kbai").url("https://github.com/kbai"))
                        .license(new License().name("Apache 2.0")));
    }
}
