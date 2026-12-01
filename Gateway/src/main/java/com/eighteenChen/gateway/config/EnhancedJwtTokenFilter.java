package com.eighteenChen.gateway.config;

import com.alibaba.cloud.commons.lang.StringUtils;
import com.google.gson.Gson;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.security.gateway.GatewayRequestTrust;

import jakarta.annotation.Resource;
import java.nio.charset.StandardCharsets;
import com.eighteenChen.framework.security.api.ApiAccessPolicyCache;

/**
 * 增强的JWT认证过滤器
 * 支持微服务架构的认证和授权，包含完整的错误处理和日志记录
 *
 * @author qiemengyan
 */
@Component
@Slf4j
public class EnhancedJwtTokenFilter implements GlobalFilter, Ordered {

    private static final String HEADER_GATEWAY_REQUEST = "X-Gateway-Request";
    private static final String HEADER_GATEWAY_TIMESTAMP = "X-Gateway-Timestamp";
    private static final String HEADER_GATEWAY_SIGNATURE = "X-Gateway-Signature";
    private static final String HEADER_INTERNAL_SERVICE = "X-Internal-Service";
    private static final String HEADER_INTERNAL_TIMESTAMP = "X-Internal-Timestamp";
    private static final String HEADER_INTERNAL_SIGNATURE = "X-Internal-Signature";
    private static final String HEADER_ORIGINAL_TOKEN = "X-Original-Token";
    private static final String HEADER_USER_ID = "X-User-Id";
    private static final String HEADER_USER_ROLE = "X-User-Role";
    private static final String HEADER_USER_ROLES = "X-User-Roles";
    private static final String HEADER_TENANT_ID = "X-Tenant-Id";
    @Resource
    private LocalJwtValidator localJwtValidator;

    @Resource
    private GatewayApiPermissionResolver apiPermissionResolver;

    @Value("${miosen.deploy.jwt.secret:}")
    private String gatewayTrustSecret;

    /** 接口文档/调试端点仅平台管理员可访问，避免向租户暴露全量接口契约。 */
    private static final String[] ADMIN_ONLY_DOC_PATHS = {
            "/v3/api-docs", "/swagger-ui", "/webjars/swagger-ui"
    };

    public EnhancedJwtTokenFilter() {
        log.info("增强的JWT认证过滤器加载");
    }

    @Override
    public int getOrder() {
        return -1000;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String url = exchange.getRequest().getURI().getPath();
        String method = exchange.getRequest().getMethod().name();

        log.info("[Gateway] {} {}", method, url);
        ServerWebExchange sanitizedExchange = removeUntrustedIdentityHeaders(exchange);

        // 独立预览域名由实例会话授权；项目自己的 API 路径不能套用平台菜单策略。

        if (isLocalHealthEndpoint(url, method)) {
            return chain.filter(sanitizedExchange);
        }

        // 预检请求不携带 Authorization，必须先建立网关信任头再交给下游处理。
        if ("OPTIONS".equalsIgnoreCase(method)) {
            return chain.filter(addGatewayTrustHeaders(sanitizedExchange));
        }

        return apiPermissionResolver.resolve(sanitizedExchange)
                .flatMap(policy -> applyApiPolicy(sanitizedExchange, chain, policy))
                .onErrorResume(GatewayApiPermissionResolver.ApiPolicyUnavailableException.class,
                        error -> serviceUnavailable(exchange.getResponse(), "接口访问策略暂不可用，请稍后重试"));
    }

    private ServerWebExchange removeUntrustedIdentityHeaders(ServerWebExchange exchange) {
        ServerHttpRequest request = exchange.getRequest().mutate()
                .headers(headers -> {
                    headers.remove(HEADER_GATEWAY_REQUEST);
                    headers.remove(HEADER_GATEWAY_TIMESTAMP);
                    headers.remove(HEADER_GATEWAY_SIGNATURE);
                    headers.remove(HEADER_INTERNAL_SERVICE);
                    headers.remove(HEADER_INTERNAL_TIMESTAMP);
                    headers.remove(HEADER_INTERNAL_SIGNATURE);
                    headers.remove(HEADER_ORIGINAL_TOKEN);
                    headers.remove(HEADER_USER_ID);
                    headers.remove(HEADER_USER_ROLE);
                    headers.remove(HEADER_USER_ROLES);
                    headers.remove(HEADER_TENANT_ID);
                })
                .build();
        return exchange.mutate().request(request).build();
    }

    private ServerWebExchange addGatewayTrustHeaders(ServerWebExchange exchange) {
        ServerHttpRequest request = exchange.getRequest();
        String timestamp = Long.toString(System.currentTimeMillis());
        String signature = GatewayRequestTrust.sign(
                gatewayTrustSecret, timestamp, request.getMethod().name(),
                GatewayApiPermissionResolver.resolveDownstreamPath(exchange),
                request.getHeaders().getFirst(HEADER_USER_ID),
                request.getHeaders().getFirst(HEADER_TENANT_ID),
                request.getHeaders().getFirst(HEADER_USER_ROLE),
                request.getHeaders().getFirst(HEADER_USER_ROLES));
        if (signature == null) {
            throw new IllegalStateException("miosen.deploy.jwt.secret 未配置，无法建立网关信任");
        }

        ServerHttpRequest trustedRequest = request.mutate()
                .headers(headers -> {
                    headers.set(HEADER_GATEWAY_REQUEST, "true");
                    headers.set(HEADER_GATEWAY_TIMESTAMP, timestamp);
                    headers.set(HEADER_GATEWAY_SIGNATURE, signature);
                })
                .build();
        return exchange.mutate().request(trustedRequest).build();
    }

    private boolean isLocalHealthEndpoint(String url, String method) {
        if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
            return false;
        }
        return "/actuator/health".equals(url) || url.startsWith("/actuator/health/");
    }

    /**
     * 接口策略由接口管理统一控制：公开接口允许匿名访问，其余接口必须通过 JWT 认证。
     */
    private Mono<Void> applyApiPolicy(ServerWebExchange exchange, GatewayFilterChain chain, int policy) {
        if (policy == ApiAccessPolicyCache.POLICY_DISABLED) {
            return forbidden(exchange.getResponse(), "接口未登记或已停用");
        }

        String token = extractToken(exchange);
        if (policy == ApiAccessPolicyCache.PERM_TYPE_PUBLIC) {
            if (StringUtils.isNotBlank(token) && localJwtValidator.validateToken(token)) {
                ServerWebExchange authenticatedExchange = addUserInfoToHeaders(exchange, token);
                return chain.filter(addGatewayTrustHeaders(authenticatedExchange));
            }
            return chain.filter(addGatewayTrustHeaders(exchange));
        }

        if (StringUtils.isBlank(token)) {
            log.warn("[Gateway] {} 缺少认证 token", exchange.getRequest().getURI().getPath());
            return authError(exchange.getResponse(), "缺少认证token，请先登录");
        }
        return validateTokenAndProceed(exchange, chain, token);
    }

    /**
     * 提取token
     */
    private String extractToken(ServerWebExchange exchange) {
        ServerHttpRequest request = exchange.getRequest();

        // 优先从Authorization Header中获取Bearer token
        String authHeader = request.getHeaders().getFirst("Authorization");
        if (StringUtils.isNotBlank(authHeader) && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }

        // 兼容旧的token header
        String token = request.getHeaders().getFirst("token");
        if (StringUtils.isNotBlank(token)) {
            return token;
        }

        // WebSocket请求从查询参数获取
        if (request.getHeaders().get("Sec-WebSocket-Key") != null) {
            token = request.getQueryParams().getFirst("token");
            if (StringUtils.isNotBlank(token)) {
                return token;
            }
        }

        return null;
    }

    /**
     * 验证token并继续处理
     */
    private Mono<Void> validateTokenAndProceed(ServerWebExchange exchange,
                                               GatewayFilterChain chain,
                                               String token) {
        // 使用本地JWT验证器，避免阻塞调用
        boolean isValid = localJwtValidator.validateToken(token);

        if (isValid) {
            if (isAdminOnlyDocPath(exchange.getRequest().getURI().getPath())
                    && !isAdminToken(token)) {
                log.warn("[Gateway] 非管理员访问接口文档被拒绝: {}", exchange.getRequest().getURI().getPath());
                return forbidden(exchange.getResponse(), "接口文档仅平台管理员可访问");
            }
            // 将用户信息添加到请求头中，供下游服务使用
            ServerWebExchange mutatedExchange = addUserInfoToHeaders(exchange, token);
            String userId = mutatedExchange.getRequest().getHeaders().getFirst("X-User-Id");
            log.info("[Gateway] Token验证成功, X-User-Id={}", userId);
            return chain.filter(addGatewayTrustHeaders(mutatedExchange));
        } else {
            log.warn("[Gateway] Token验证失败");
            return authError(exchange.getResponse(), "Token已过期或无效，请重新登录");
        }
    }

    /**
     * 将用户信息添加到请求头中
     */
    private ServerWebExchange addUserInfoToHeaders(ServerWebExchange exchange, String token) {
        try {
            Long userId = localJwtValidator.getUserIdFromToken(token);
            String userRole = localJwtValidator.getRoleFromToken(token);
            String userRoles = localJwtValidator.getRolesFromToken(token);
            Long tenantId = localJwtValidator.getTenantIdFromToken(token);

            ServerHttpRequest request = exchange.getRequest();
            ServerHttpRequest.Builder builder = request.mutate();

            builder.headers(headers -> {
                headers.remove(HEADER_ORIGINAL_TOKEN);
                headers.remove(HEADER_USER_ID);
                headers.remove(HEADER_USER_ROLE);
                headers.remove(HEADER_USER_ROLES);
                headers.remove(HEADER_TENANT_ID);
                headers.set(HEADER_ORIGINAL_TOKEN, token);
                if (userId != null) {
                    headers.set(HEADER_USER_ID, userId.toString());
                }
                if (userRole != null) {
                    headers.set(HEADER_USER_ROLE, userRole);
                }
                if (userRoles != null) {
                    headers.set(HEADER_USER_ROLES, userRoles);
                }
                if (tenantId != null) {
                    headers.set(HEADER_TENANT_ID, tenantId.toString());
                }
            });

            ServerWebExchange mutatedExchange = exchange.mutate().request(builder.build()).build();

            log.debug("用户信息已添加到请求头 - 用户ID: {}, 角色数: {}, 租户ID: {}",
                    userId, userRoles == null ? 0 : userRoles.split(",").length, tenantId);

            return mutatedExchange;

        } catch (Exception e) {
            log.warn("添加用户信息到请求头失败: {}", e.getMessage());
            return exchange;
        }
    }

    private boolean isAdminOnlyDocPath(String path) {
        if (path == null || path.isEmpty()) {
            return false;
        }
        for (String prefix : ADMIN_ONLY_DOC_PATHS) {
            if (path.contains(prefix)) {
                return true;
            }
        }
        return false;
    }

    private boolean isAdminToken(String token) {
        String roles = localJwtValidator.getRolesFromToken(token);
        if (roles == null || roles.isEmpty()) {
            String role = localJwtValidator.getRoleFromToken(token);
            roles = role == null ? "" : role;
        }
        for (String flag : roles.split(",")) {
            if ("ROLE_ADMIN".equals(flag.trim())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 认证错误响应
     */
    private Mono<Void> authError(ServerHttpResponse response, String message) {
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().add("Content-Type", "application/json;charset=UTF-8");

        Result<Object> result = Result.error(Constants.CODE_401, message);
        String jsonResult = new Gson().toJson(result);

        log.info("认证失败响应: {}", jsonResult);

        DataBuffer buffer = response.bufferFactory()
                .wrap(jsonResult.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Flux.just(buffer));
    }

    private Mono<Void> forbidden(ServerHttpResponse response, String message) {
        return error(response, HttpStatus.FORBIDDEN, Constants.CODE_403, message);
    }

    private Mono<Void> serviceUnavailable(ServerHttpResponse response, String message) {
        return error(response, HttpStatus.SERVICE_UNAVAILABLE, Constants.CODE_503, message);
    }

    private Mono<Void> error(ServerHttpResponse response, HttpStatus status, Integer code, String message) {
        response.setStatusCode(status);
        response.getHeaders().add("Content-Type", "application/json;charset=UTF-8");
        String jsonResult = new Gson().toJson(Result.error(code, message));
        DataBuffer buffer = response.bufferFactory().wrap(jsonResult.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Flux.just(buffer));
    }

}
