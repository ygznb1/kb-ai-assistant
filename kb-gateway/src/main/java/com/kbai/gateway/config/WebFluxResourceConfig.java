package com.kbai.gateway.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.config.ResourceHandlerRegistry;
import org.springframework.web.reactive.config.WebFluxConfigurer;

/**
 * WebFlux 静态资源配置：
 * 让网关能正确服务 Knife4j UI 的 webjars 静态资源（JS/CSS/图片等）。
 * Spring Cloud Gateway 2025.0.0 默认不注册 /webjars/** 资源处理器，
 * 需手动指向 classpath:/META-INF/resources/webjars/。
 */
@Configuration
public class WebFluxResourceConfig implements WebFluxConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/webjars/**")
                .addResourceLocations("classpath:/META-INF/resources/webjars/");
        registry.addResourceHandler("/favicon.ico")
                .addResourceLocations("classpath:/META-INF/resources/");
    }
}
