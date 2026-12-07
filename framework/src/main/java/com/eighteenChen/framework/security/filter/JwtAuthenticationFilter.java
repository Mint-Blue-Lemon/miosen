package com.eighteenChen.framework.security.filter;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.LoginUserSessionCodec;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.common.util.time.TokenTimeUtil;
import com.eighteenChen.framework.common.util.web.UserAgentUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.framework.security.context.InternalServiceRequestContext;
import com.eighteenChen.framework.security.api.ApiAccessPolicyCache;
import com.eighteenChen.framework.web.service.ApiSyncService;
import com.eighteenChen.framework.security.gateway.GatewayRequestTrust;
import com.eighteenChen.framework.security.gateway.InternalServiceRequestTrust;
import com.eighteenChen.framework.security.token.JwtAuthenticationToken;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * JWT 认证过滤器。
 */
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();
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
    private static final List<String> DIRECT_HEALTH_URLS = List.of(
            "/actuator/health",
            "/actuator/health/**"
    );

    private final RedisUtils redisUtils;
    private final ApiSyncService apiSyncService;
    private final String deployMode;
    private final TenantProperties tenantProperties;

    @Value("${miosen.deploy.jwt.secret:}")
    private String secret;

    @Value("${miosen.deploy.integrated:false}")
    private boolean integrated;

    public JwtAuthenticationFilter(RedisUtils redisUtils, ApiSyncService apiSyncService, String deployMode,
                                   TenantProperties tenantProperties) {
        this.redisUtils = redisUtils;
        this.apiSyncService = apiSyncService;
        this.deployMode = deployMode != null ? deployMode : "standalone";
        this.tenantProperties = tenantProperties;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        try {
            InternalRequestTrust internalTrust = verifyInternalRequest(request);
            if (internalTrust.headersPresent() && !internalTrust.trusted()) {
                sendAuthError(response, "内部服务签名无效或已过期");
                return;
            }
            if (internalTrust.trusted()) {
                InternalServiceRequestContext.markTrusted(request, internalTrust.sourceService());
            }
            if ("gateway".equals(deployMode)) {
                doGatewayFilter(request, response, filterChain, internalTrust);
            } else {
                doStandaloneFilter(request, response, filterChain, internalTrust);
            }
        } finally {
            SecurityContextHolder.clearContext();
            TenantUtils.clear();
        }
    }

    private void doGatewayFilter(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain,
                                 InternalRequestTrust internalTrust)
            throws ServletException, IOException {
        if (isDirectHealthRequest(request)) {
            filterChain.doFilter(request, response);
            return;
        }
        String userIdHeader = request.getHeader(HEADER_USER_ID);
        String tenantIdHeader = request.getHeader(HEADER_TENANT_ID);
        String roleHeader = request.getHeader(HEADER_USER_ROLE);
        String rolesHeader = request.getHeader(HEADER_USER_ROLES);
        boolean trustedGatewayRequest = "true".equalsIgnoreCase(request.getHeader(HEADER_GATEWAY_REQUEST))
                && GatewayRequestTrust.verify(
                secret,
                request.getHeader(HEADER_GATEWAY_TIMESTAMP),
                request.getHeader(HEADER_GATEWAY_SIGNATURE),
                request.getMethod(),
                request.getRequestURI(),
                userIdHeader,
                tenantIdHeader,
                roleHeader,
                rolesHeader);
        if (!trustedGatewayRequest && !internalTrust.trusted()) {
            sendAuthError(response, "请求必须通过网关或可信内部服务访问");
            return;
        }
        if (internalTrust.trusted()) {
            log.debug("[Security] 接受来自 {} 的内部服务请求", internalTrust.sourceService());
        }

        continueTrustedRequest(request, response, filterChain);
    }

    private void continueTrustedRequest(HttpServletRequest request, HttpServletResponse response,
                                        FilterChain filterChain) throws ServletException, IOException {
        String userIdHeader = request.getHeader(HEADER_USER_ID);
        String tenantIdHeader = request.getHeader(HEADER_TENANT_ID);
        String roleHeader = request.getHeader(HEADER_USER_ROLE);

        Long tenantId = null;
        if (tenantProperties.isEnabled() && StrUtil.isNotBlank(tenantIdHeader)) {
            tenantId = parsePositiveLong(tenantIdHeader);
            if (tenantId == null) {
                sendAuthError(response, "可信请求携带的租户身份无效");
                return;
            }
        }
        if (StrUtil.isBlank(userIdHeader)) {
            if (tenantId != null) {
                TenantUtils.setTenantId(tenantId);
            }
            filterChain.doFilter(request, response);
            return;
        }

        Long userId = parsePositiveLong(userIdHeader);
        if (userId == null) {
            sendAuthError(response, "可信请求携带的用户身份无效");
            return;
        }

        if (tenantProperties.isEnabled() && tenantId == null) {
            sendAuthError(response, "可信请求携带的用户身份缺少租户信息");
            return;
        }

        String headerRole = stripQuotes(roleHeader);
        List<String> headerRoleFlags = getRoleHeaders(request, headerRole);

        // 网关只传递身份头，数据权限所需的角色对象和部门列表从共享 Redis 恢复。
        LoginUser loginUser = loadUserFromRedis(userId);
        if (loginUser == null) {
            // 带用户身份的请求必须能恢复完整会话。不能再用最小用户继续向下执行，
            // 否则权限校验会退化成 403，前端也无法判断应该重新登录还是申请权限。
            log.warn("可信请求未找到用户会话，userId={}，要求重新登录", userId);
            sendAuthError(response, "登录会话已过期，请重新登录");
            return;
        }
        loginUser.setId(userId);
        String role = StrUtil.isNotBlank(headerRole)
                ? headerRole
                : stripQuotes(loginUser.getRole());
        List<String> roleFlags = getCachedRoleFlags(loginUser);
        if (roleFlags.isEmpty()) {
            roleFlags = headerRoleFlags;
        }
        if (StrUtil.isBlank(role)) {
            role = roleFlags.stream().findFirst().orElse(null);
        }
        loginUser.setRole(role);
        loginUser.setRoleFlags(roleFlags);
        loginUser.setTenantId(tenantId);
        String roles = String.join(",", roleFlags);
        setAuthentication(userId, role, roles, tenantId, loginUser);
        filterChain.doFilter(request, response);
    }

    private void doStandaloneFilter(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain,
                                    InternalRequestTrust internalTrust)
            throws ServletException, IOException {
        if (internalTrust.trusted()) {
            log.debug("[Security] 单体模式接受来自 {} 的内部服务请求", internalTrust.sourceService());
            continueTrustedRequest(request, response, filterChain);
            return;
        }
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            filterChain.doFilter(request, response);
            return;
        }
        if (isDirectHealthRequest(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        int policy;
        try {
            policy = apiSyncService.getPermType(request);
        } catch (IllegalArgumentException invalidVersion) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        } catch (Exception e) {
            log.error("读取接口访问策略失败: {} {}", request.getMethod(), request.getRequestURI(), e);
            sendServiceUnavailable(response, "接口访问策略暂不可用，请稍后重试");
            return;
        }
        if (policy == ApiAccessPolicyCache.POLICY_DISABLED) {
            sendForbidden(response, "接口未登记或已停用");
            return;
        }

        boolean authenticationRequired = policy != ApiAccessPolicyCache.PERM_TYPE_PUBLIC;
        if (authenticationRequired && StrUtil.isBlank(extractToken(request))) {
            sendAuthError(response, "缺少认证token，请先登录");
            return;
        }

        HttpServletRequest authenticatedRequest = authenticateStandalone(request, authenticationRequired);
        if (authenticatedRequest == null) {
            sendAuthError(response, "Token已过期或无效，请重新登录");
            return;
        }
        filterChain.doFilter(authenticatedRequest, response);
    }

    private InternalRequestTrust verifyInternalRequest(HttpServletRequest request) {
        String sourceService = request.getHeader(HEADER_INTERNAL_SERVICE);
        String timestamp = request.getHeader(HEADER_INTERNAL_TIMESTAMP);
        String signature = request.getHeader(HEADER_INTERNAL_SIGNATURE);
        boolean headersPresent = StrUtil.isNotBlank(sourceService)
                || StrUtil.isNotBlank(timestamp)
                || StrUtil.isNotBlank(signature);
        if (!headersPresent) {
            return new InternalRequestTrust(false, false, null);
        }

        if (integrated) {
            return new InternalRequestTrust(true, false, null);
        }

        boolean trusted = InternalServiceRequestTrust.verify(
                secret,
                timestamp,
                signature,
                request.getMethod(),
                request.getRequestURI(),
                sourceService,
                request.getHeader(HEADER_USER_ID),
                request.getHeader(HEADER_TENANT_ID),
                request.getHeader(HEADER_USER_ROLE),
                request.getHeader(HEADER_USER_ROLES));
        return new InternalRequestTrust(true, trusted, sourceService);
    }

    private HttpServletRequest authenticateStandalone(HttpServletRequest request, boolean required) {
        String token = extractToken(request);
        if (StrUtil.isBlank(token)) {
            return required ? null : request;
        }

        Claims claims = parseJWT(token);
        Long userId = parseUserId(claims);
        if (claims == null || userId == null) {
            return required ? null : request;
        }

        String clientIp = getClientIp(request);
        String device = getDevice(request);
        String tokenKey = RedisKeys.userToken(userId, device, clientIp);
        if (!redisUtils.hasKey(tokenKey)) {
            return required ? null : request;
        }
        if (required) {
            redisUtils.expire(tokenKey, TokenTimeUtil.getAccessTokenMillisecondsTime(), TimeUnit.MILLISECONDS);
        }

        LoginUser loginUser = loadUserFromRedis(userId);
        if (loginUser == null) {
            return required ? null : request;
        }

        Long tenantId = tenantProperties.isEnabled() ? getValidTenantId(claims) : null;
        if (tenantProperties.isEnabled() && tenantId == null) {
            return required ? null : request;
        }
        List<String> roleFlags = getRoleClaims(claims);
        String role = getPrimaryRole(claims, roleFlags);
        String roles = String.join(",", roleFlags);
        if (tenantId != null) {
            loginUser.setTenantId(tenantId);
        }
        if (!roleFlags.isEmpty()) {
            loginUser.setRoleFlags(roleFlags);
        }
        if (StrUtil.isNotBlank(role)) {
            loginUser.setRole(role);
        }
        setAuthentication(userId, role, roles, tenantId, loginUser);
        return wrapRequestWithUserInfo(request, userId, role, roles, tenantId, clientIp, token);
    }

    private void setAuthentication(Long userId, String role, String roles, Long tenantId, LoginUser loginUser) {
        JwtAuthenticationToken auth = new JwtAuthenticationToken(userId, role, roles, loginUser);
        SecurityContextHolder.getContext().setAuthentication(auth);
        if (tenantId != null) {
            TenantUtils.setTenantId(tenantId);
        }
    }

    private LoginUser loadUserFromRedis(Long userId) {
        try {
            String userJson = redisUtils.get(RedisKeys.user(userId));
            if (StrUtil.isNotBlank(userJson)) {
                return LoginUserSessionCodec.decode(userJson);
            }
        } catch (Exception e) {
            log.warn("读取可信请求用户缓存失败，userId={}, message={}", userId, e.getMessage());
        }
        return null;
    }

    private List<String> getCachedRoleFlags(LoginUser loginUser) {
        List<String> roleFlags = new ArrayList<>();
        if (loginUser.getRoleFlags() != null) {
            roleFlags.addAll(loginUser.getRoleFlags());
        }
        if (roleFlags.isEmpty() && loginUser.getRoles() != null) {
            loginUser.getRoles().stream()
                    .filter(role -> role != null && StrUtil.isNotBlank(role.getFlag()))
                    .map(role -> stripQuotes(role.getFlag()))
                    .forEach(roleFlags::add);
        }
        if (roleFlags.isEmpty() && StrUtil.isNotBlank(loginUser.getRole())) {
            roleFlags.add(stripQuotes(loginUser.getRole()));
        }
        return roleFlags.stream()
                .map(this::stripQuotes)
                .filter(StrUtil::isNotBlank)
                .distinct()
                .toList();
    }

    private Long parsePositiveLong(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        try {
            long parsed = Long.parseLong(value);
            return parsed > 0 ? parsed : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private List<String> getRoleHeaders(HttpServletRequest request, String primaryRole) {
        List<String> roles = new ArrayList<>();
        String rawRoles = request.getHeader(HEADER_USER_ROLES);
        if (StrUtil.isNotBlank(rawRoles)) {
            for (String rawRole : rawRoles.split(",")) {
                String role = stripQuotes(rawRole.trim());
                if (StrUtil.isNotBlank(role)) {
                    roles.add(role);
                }
            }
        }
        if (roles.isEmpty() && StrUtil.isNotBlank(primaryRole)) {
            roles.add(primaryRole);
        }
        return roles.stream().distinct().toList();
    }

    private boolean isDirectHealthRequest(HttpServletRequest request) {
        String method = request.getMethod();
        if (!"GET".equalsIgnoreCase(method) && !"HEAD".equalsIgnoreCase(method)) {
            return false;
        }
        String[] requestPaths = {request.getRequestURI(), request.getServletPath()};
        for (String pattern : DIRECT_HEALTH_URLS) {
            for (String requestPath : requestPaths) {
                if (StrUtil.isNotBlank(requestPath) && PATH_MATCHER.match(pattern, requestPath)) {
                    return true;
                }
            }
        }
        return false;
    }

    private String extractToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        String token = request.getHeader("token");
        return StrUtil.isNotBlank(token) ? token : null;
    }

    private Claims parseJWT(String jwt) {
        if (StrUtil.isBlank(jwt)) {
            return null;
        }
        try {
            SecretKey key = Keys.hmacShaKeyFor(Base64.decodeBase64(secret));
            return Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(jwt)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            return null;
        } catch (Exception e) {
            log.debug("JWT 验证失败: {}", e.getClass().getSimpleName());
            return null;
        }
    }

    private Long parseUserId(Claims claims) {
        if (claims == null || StrUtil.isBlank(claims.getId())) {
            return null;
        }
        try {
            return Long.parseLong(claims.getId());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Long getTenantId(Claims claims) {
        if (claims == null) {
            return null;
        }
        Object value = claims.get("tenantId");
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(value.toString());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private boolean isValidTenantId(Long tenantId) {
        return tenantId != null && tenantId > 0;
    }

    private Long getValidTenantId(Claims claims) {
        Long tenantId = getTenantId(claims);
        return isValidTenantId(tenantId) ? tenantId : null;
    }

    private List<String> getRoleClaims(Claims claims) {
        if (claims == null) {
            return Collections.emptyList();
        }
        Object value = claims.get("roles");
        List<String> roles = new ArrayList<>();
        if (value instanceof Collection<?> collection) {
            roles.addAll(collection.stream()
                    .map(String::valueOf)
                    .map(this::stripQuotes)
                    .filter(StrUtil::isNotBlank)
                    .collect(Collectors.toList()));
        } else if (value != null) {
            String rawRoles = stripQuotes(value.toString());
            for (String rawRole : rawRoles.replace("[", "").replace("]", "").split(",")) {
                String role = stripQuotes(rawRole.trim());
                if (StrUtil.isNotBlank(role)) {
                    roles.add(role);
                }
            }
        }
        if (roles.isEmpty() && StrUtil.isNotBlank(claims.getSubject())) {
            roles.add(stripQuotes(claims.getSubject()));
        }
        return roles.stream().distinct().toList();
    }

    private String getPrimaryRole(Claims claims, List<String> roles) {
        String subject = claims == null ? null : stripQuotes(claims.getSubject());
        return StrUtil.isNotBlank(subject) ? subject : roles.stream().findFirst().orElse(null);
    }

    private HttpServletRequest wrapRequestWithUserInfo(HttpServletRequest request, Long userId,
            String role, String roles, Long tenantId, String clientIp, String token) {
        Map<String, String> headers = new HashMap<>();
        headers.put(HEADER_ORIGINAL_TOKEN, token);
        headers.put(HEADER_USER_ID, userId.toString());
        if (role != null) {
            headers.put(HEADER_USER_ROLE, role);
        }
        if (roles != null) {
            headers.put(HEADER_USER_ROLES, roles);
        }
        if (tenantId != null) {
            headers.put(HEADER_TENANT_ID, tenantId.toString());
        }
        headers.put("X-Client-IP", clientIp);
        return new HeaderWrapper(request, headers);
    }

    private String getClientIp(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (StrUtil.isNotBlank(ip) && !"unknown".equalsIgnoreCase(ip)) {
            return normalizeIp(ip.split(",")[0].trim());
        }
        ip = request.getHeader("X-Real-IP");
        if (StrUtil.isNotBlank(ip) && !"unknown".equalsIgnoreCase(ip)) {
            return normalizeIp(ip);
        }
        return normalizeIp(request.getRemoteAddr());
    }

    private String normalizeIp(String ip) {
        if ("0:0:0:0:0:0:0:1".equals(ip)) {
            return "127.0.0.1";
        }
        return ip != null ? ip : "unknown";
    }

    private String getDevice(HttpServletRequest request) {
        return UserAgentUtils.getUserOperatingSystem(request);
    }

    private String stripQuotes(String value) {
        if (value == null) {
            return null;
        }
        String result = value.trim();
        if (result.length() >= 2 && result.startsWith("\"") && result.endsWith("\"")) {
            return result.substring(1, result.length() - 1);
        }
        return result;
    }

    private void sendAuthError(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json;charset=UTF-8");
        Result<Object> result = Result.error(Constants.CODE_401, message);
        response.getWriter().write(JSON.toJSONString(result));
    }

    private void sendForbidden(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(JSON.toJSONString(Result.error(Constants.CODE_403, message)));
    }

    private void sendServiceUnavailable(HttpServletResponse response, String message) throws IOException {
        response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(JSON.toJSONString(Result.error(Constants.CODE_503, message)));
    }

    private record InternalRequestTrust(boolean headersPresent, boolean trusted, String sourceService) {
    }

    private static class HeaderWrapper extends HttpServletRequestWrapper {
        private final Map<String, String> customHeaders;

        HeaderWrapper(HttpServletRequest request, Map<String, String> customHeaders) {
            super(request);
            this.customHeaders = customHeaders;
        }

        @Override
        public String getHeader(String name) {
            String value = customHeaders.get(name);
            return value != null ? value : super.getHeader(name);
        }

        @Override
        public Enumeration<String> getHeaderNames() {
            Set<String> names = new HashSet<>(Collections.list(super.getHeaderNames()));
            names.addAll(customHeaders.keySet());
            return Collections.enumeration(names);
        }

        @Override
        public Enumeration<String> getHeaders(String name) {
            String value = customHeaders.get(name);
            if (value != null) {
                return Collections.enumeration(Collections.singletonList(value));
            }
            return super.getHeaders(name);
        }
    }
}
