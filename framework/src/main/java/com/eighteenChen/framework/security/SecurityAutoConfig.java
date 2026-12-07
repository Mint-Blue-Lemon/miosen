package com.eighteenChen.framework.security;

import com.eighteenChen.framework.auth.DeployModeProperties;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.framework.security.filter.JwtAuthenticationFilter;
import com.eighteenChen.framework.security.api.ApiVersionProperties;
import com.eighteenChen.framework.web.service.ApiSyncService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Spring Security 自动配置
 * 仅在 Servlet 类型的应用中生效（不影响 Gateway 的 WebFlux 环境）
 */
@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnProperty(name = "miosen.security.enabled", havingValue = "true", matchIfMissing = true)
@EnableWebSecurity
@Slf4j
public class SecurityAutoConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
            JwtAuthenticationFilter jwtAuthenticationFilter,
            CorsConfigurationSource corsConfigurationSource,
            DeployModeProperties deployModeProperties) throws Exception {

        String deployMode = deployModeProperties.getMode();

        http
            .csrf(AbstractHttpConfigurer::disable);

        if ("gateway".equalsIgnoreCase(deployMode)) {
            // 网关模式由 Gateway 统一处理浏览器跨域，下游只校验网关信任头。
            http.cors(AbstractHttpConfigurer::disable);
        } else {
            // 直连服务模式由当前服务负责跨域校验。
            http.cors(cors -> cors.configurationSource(corsConfigurationSource));
        }

        http
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            // 接口认证和接口权限统一由自定义过滤器、PermissionAspect 按 sys_api 控制。
            .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        log.info("[Security] Spring Security 已启用, 模式: {}, Session: STATELESS", deployMode);
        return http.build();
    }

    @Bean
    public JwtAuthenticationFilter jwtAuthenticationFilter(RedisUtils redisUtils,
            TenantProperties tenantProperties,
            DeployModeProperties deployModeProperties,
            ApiSyncService apiSyncService) {

        String deployMode = deployModeProperties.getMode();
        log.info("[Security] JWT 认证过滤器注册, 模式: {}, 接口策略来源: sys_api", deployMode);
        return new JwtAuthenticationFilter(redisUtils, apiSyncService, deployMode, tenantProperties);
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${cors.allowed-origins:http://localhost:*,http://127.0.0.1:*}") String allowedOrigins,
            ApiVersionProperties apiVersions) {

        CorsConfiguration config = new CorsConfiguration();
        config.setAllowCredentials(true);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "token", "X-Requested-With", apiVersions.getHeader()));
        config.setMaxAge(3600L);

        for (String origin : allowedOrigins.split(",")) {
            String value = origin.trim();
            if (value.isEmpty()) continue;
            if (value.contains("*")) {
                config.addAllowedOriginPattern(value);
            } else {
                config.addAllowedOrigin(value);
            }
        }

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);

        log.info("[Security] CORS 已配置，允许的来源: {}", allowedOrigins);
        return source;
    }
}
