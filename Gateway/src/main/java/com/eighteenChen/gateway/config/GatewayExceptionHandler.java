package com.eighteenChen.gateway.config;

import com.google.gson.Gson;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;

/**
 * Gateway全局异常处理器
 * 确保所有错误都返回标准JSON格式，而不是空响应
 */
@Order(-1)
@Component
@Slf4j
public class GatewayExceptionHandler implements WebExceptionHandler {

    private final Gson gson = new Gson();

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
        ServerHttpResponse response = exchange.getResponse();

        if (response.isCommitted()) {
            return Mono.error(ex);
        }

        int code;
        String message;

        if (ex instanceof ResponseStatusException) {
            ResponseStatusException rse = (ResponseStatusException) ex;
            code = rse.getStatusCode().value();
            message = rse.getReason();
            if (message == null || message.isBlank()) {
                message = rse.getStatusCode().toString();
            }
        } else {
            code = HttpStatus.INTERNAL_SERVER_ERROR.value();
            message = ex.getMessage();
            if (message == null || message.isBlank()) {
                message = "网关内部错误";
            }
        }

        log.error("[Gateway] {} {} -> {} {}",
                exchange.getRequest().getMethod(),
                exchange.getRequest().getURI().getPath(),
                code, message, ex);

        response.setStatusCode(HttpStatus.valueOf(code));
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        String body = gson.toJson(new ErrorResult(code, message));
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    private static class ErrorResult {
        int code;
        String msg;
        ErrorResult(int code, String msg) {
            this.code = code;
            this.msg = msg;
        }
    }
}
