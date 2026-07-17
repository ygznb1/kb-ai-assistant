package com.kbai.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.UUID;

/**
 * 全局请求日志过滤器：记录请求路径、耗时，并注入请求ID便于链路追踪
 */
@Slf4j
@Component
public class RequestLogFilter implements GlobalFilter, Ordered {

    private static final String REQUEST_ID = "X-Request-Id";
    private static final String START_TIME = "requestStartTime";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String headerId = request.getHeaders().getFirst(REQUEST_ID);
        final String requestId = (headerId == null)
                ? UUID.randomUUID().toString().replace("-", "")
                : headerId;
        exchange.getRequest().mutate().header(REQUEST_ID, requestId).build();
        exchange.getAttributes().put(START_TIME, System.currentTimeMillis());

        log.info("[{}] {} {} 开始请求", requestId, request.getMethod(), request.getURI().getPath());

        return chain.filter(exchange).then(Mono.fromRunnable(() -> {
            Long start = (Long) exchange.getAttribute(START_TIME);
            long cost = start == null ? 0 : System.currentTimeMillis() - start;
            log.info("[{}] 请求结束，耗时 {}ms", requestId, cost);
        }));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
