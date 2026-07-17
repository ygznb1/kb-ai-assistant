package com.kbai.service.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j / OpenAPI3 接口文档配置（kb-service 文档管理服务）
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI documentServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("知识库文档管理服务 API")
                        .description("kb-service 提供文档 CRUD、分页查询、文档上传触发向量化入库等接口")
                        .version("1.0.0")
                        .contact(new Contact().name("kbai").url("https://github.com/kbai"))
                        .license(new License().name("Apache 2.0")));
    }
}
