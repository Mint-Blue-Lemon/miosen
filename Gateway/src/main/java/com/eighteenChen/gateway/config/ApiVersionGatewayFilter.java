package com.eighteenChen.gateway.config;

import com.eighteenChen.framework.security.api.ApiVersionProperties;
import com.eighteenChen.framework.security.api.ApiVersions;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Component
public class ApiVersionGatewayFilter implements GlobalFilter, Ordered {
    private final ApiVersionProperties properties;

    public ApiVersionGatewayFilter(ApiVersionProperties properties) {
        this.properties = properties;
    }

    @Override
    public int getOrder() { return -1100; }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        try {
            String version = ApiVersions.resolve(exchange.getRequest().getHeaders().get(properties.getHeader()),
                    properties.getDefaultVersion());
            return chain.filter(exchange.mutate().request(exchange.getRequest().mutate()
                    .headers(headers -> headers.set(properties.getHeader(), version)).build()).build());
        } catch (IllegalArgumentException invalid) {
            exchange.getResponse().setStatusCode(HttpStatus.BAD_REQUEST);
            return exchange.getResponse().setComplete();
        }
    }
}
