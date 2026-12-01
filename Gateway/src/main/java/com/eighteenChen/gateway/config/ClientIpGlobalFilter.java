package com.eighteenChen.gateway.config;

import com.alibaba.cloud.commons.lang.StringUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;

/**
 * 客户端IP传递过滤器
 * 对所有请求（包括跳过认证的）都添加 X-Client-IP 头
 * 确保下游服务获取到的客户端IP与登录时一致，避免Redis key不匹配
 */
@Component
@Slf4j
public class ClientIpGlobalFilter implements GlobalFilter, Ordered {

    @Override
    public int getOrder() {
        // 在JWT过滤器(-1000)之前执行，确保所有请求都经过
        return -2000;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String clientIp = getClientIp(exchange);

        // 将客户端IP添加到请求头，传递给下游服务
        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .header("X-Client-IP", clientIp)
                .build();

        ServerWebExchange mutatedExchange = exchange.mutate()
                .request(mutatedRequest)
                .build();

        log.debug("[Gateway] X-Client-IP: {} -> {}", clientIp,
                exchange.getRequest().getURI().getPath());

        return chain.filter(mutatedExchange);
    }

    /**
     * 获取客户端真实IP
     * 优先从代理头获取，否则从remoteAddress获取
     */
    private String getClientIp(ServerWebExchange exchange) {
        String ip = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
        if (StringUtils.isNotBlank(ip)) {
            // X-Forwarded-For可能包含多个IP，取第一个（最初的客户端IP）
            ip = ip.split(",")[0].trim();
            if (StringUtils.isNotBlank(ip) && !"unknown".equalsIgnoreCase(ip)) {
                return normalizeIp(ip);
            }
        }
        ip = exchange.getRequest().getHeaders().getFirst("X-Real-IP");
        if (StringUtils.isNotBlank(ip) && !"unknown".equalsIgnoreCase(ip)) {
            return normalizeIp(ip);
        }
        InetSocketAddress remoteAddress = exchange.getRequest().getRemoteAddress();
        if (remoteAddress != null) {
            ip = remoteAddress.getAddress().getHostAddress();
        }
        return normalizeIp(ip);
    }

    /**
     * IP标准化：IPv6本地回环转IPv4
     */
    private String normalizeIp(String ip) {
        if ("0:0:0:0:0:0:0:1".equals(ip)) {
            return "127.0.0.1";
        }
        return ip != null ? ip : "unknown";
    }
}
