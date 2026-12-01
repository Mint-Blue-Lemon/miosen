package com.eighteenChen.gateway.config;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * SSE 流式响应支持过滤器
 *
 * 确保 Gateway 不缓冲 SSE（text/event-stream）响应，
 * 使 AI 对话的流式输出能正确透传到前端。
 */
@Component
public class SseSupportFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpResponse response = exchange.getResponse();

        // 检查响应是否为 SSE 类型
        String acceptHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.ACCEPT);
        String requestPath = exchange.getRequest().getURI().getPath();

        // 对 SSE 端点设置响应头，防止 Gateway 缓冲
        if (requestPath != null && requestPath.contains("/stream")) {
            response.getHeaders().set(HttpHeaders.CACHE_CONTROL, "no-cache");
            response.getHeaders().set(HttpHeaders.CONNECTION, "keep-alive");
            response.getHeaders().setContentType(MediaType.TEXT_EVENT_STREAM);
            response.getHeaders().set("X-Accel-Buffering", "no"); // Nginx 兼容
        }

        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        // 最高优先级，确保在其他过滤器之前设置响应头
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
