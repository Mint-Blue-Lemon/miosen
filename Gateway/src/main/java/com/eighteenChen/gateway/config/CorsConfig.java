package com.eighteenChen.gateway.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsWebFilter;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import org.springframework.util.StringUtils;
import org.springframework.web.util.pattern.PathPatternParser;

import java.util.Arrays;

@Configuration
@RefreshScope
@Slf4j
public class CorsConfig {

    @Value("${cors.allowed-origins:http://localhost:*,http://127.0.0.1:*}")
    private String allowedOrigins;

    @Bean
    @RefreshScope
    public CorsWebFilter corsFilter() {
        log.info("跨域加载，允许的来源: {}", allowedOrigins);
        CorsConfiguration config = new CorsConfiguration();
        // 允许的HTTP方法
        config.addAllowedMethod("GET");
        config.addAllowedMethod("POST");
        config.addAllowedMethod("PUT");
        config.addAllowedMethod("DELETE");
        config.addAllowedMethod("OPTIONS");
        // 允许的请求头
        config.addAllowedHeader("*");
        // 允许携带Cookie
        config.setAllowCredentials(true);
        // 精确来源和通配来源分开处理。启用凭证时不能使用无边界通配符。
        for (String origin : Arrays.asList(allowedOrigins.split(","))) {
            String value = origin.trim();
            if (value.isEmpty()) continue;
            if (value.contains("*")) {
                config.addAllowedOriginPattern(value);
            } else {
                config.addAllowedOrigin(value);
            }
        }

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource(new PathPatternParser());
        source.registerCorsConfiguration("/**", config);

        return new CorsWebFilter(source);
    }
}
