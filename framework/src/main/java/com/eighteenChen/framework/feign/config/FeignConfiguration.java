package com.eighteenChen.framework.feign.config;

import cn.hutool.core.util.StrUtil;
import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.auth.DeployModeProperties;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.security.gateway.InternalServiceRequestTrust;
import feign.RequestInterceptor;
import feign.Request;
import feign.Retryer;
import feign.RequestTemplate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Collection;
import java.util.List;
import java.util.Set;

@Slf4j
@Configuration
public class FeignConfiguration implements RequestInterceptor {

    public static final String HEADER_INTERNAL_SERVICE = "X-Internal-Service";
    public static final String HEADER_INTERNAL_TIMESTAMP = "X-Internal-Timestamp";
    public static final String HEADER_INTERNAL_SIGNATURE = "X-Internal-Signature";
    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_ROLE = "X-User-Role";
    public static final String HEADER_USER_ROLES = "X-User-Roles";
    public static final String HEADER_TENANT_ID = "X-Tenant-Id";

    private static final Set<String> FORWARD_HEADERS = Set.of(
            "authorization", "token", "cookie", "x-client-ip"
    );

    private final DeployModeProperties deployModeProperties;
    private final String applicationName;

    public FeignConfiguration(DeployModeProperties deployModeProperties,
                              @Value("${spring.application.name:}") String applicationName) {
        this.deployModeProperties = deployModeProperties;
        this.applicationName = applicationName;
        if (deployModeProperties.isGatewayMode()) {
            requireServiceTrustConfiguration();
        }
    }

    @Override
    public void apply(RequestTemplate template) {
        forwardRequestHeaders(template);
        if (StrUtil.isNotBlank(deployModeProperties.getJwt().getSecret())) {
            addInternalServiceTrust(template);
        }
    }

    @Bean
    public Request.Options miosenFeignRequestOptions(
            @Value("${miosen.feign.connect-timeout-ms:2000}") int connectTimeoutMs,
            @Value("${miosen.feign.read-timeout-ms:5000}") int readTimeoutMs) {
        return new Request.Options(
                Math.max(100, connectTimeoutMs),
                Math.max(100, readTimeoutMs),
                true);
    }

    @Bean
    public Retryer miosenFeignRetryer() {
        // 跨服务重试必须由业务幂等工作流决定，不能对任意 HTTP 请求隐式重试。
        return Retryer.NEVER_RETRY;
    }

    private void requireServiceTrustConfiguration() {
        if (StrUtil.isBlank(applicationName) || StrUtil.isBlank(deployModeProperties.getJwt().getSecret())) {
            throw new IllegalStateException(
                    "网关部署模式必须配置 spring.application.name 和 miosen.deploy.jwt.secret，"
                            + "否则无法建立服务间信任");
        }
    }

    private void forwardRequestHeaders(RequestTemplate template) {
        try {
            ServletRequestAttributes attributes =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes == null) {
                return;
            }
            HttpServletRequest request = attributes.getRequest();
            java.util.Enumeration<String> headerNames = request.getHeaderNames();
            if (headerNames == null) {
                return;
            }
            while (headerNames.hasMoreElements()) {
                String name = headerNames.nextElement();
                if (FORWARD_HEADERS.contains(name.toLowerCase())) {
                    template.header(name, request.getHeader(name));
                }
            }
        } catch (Exception e) {
            log.warn("Feign 请求头转发失败: {}", e.getMessage());
        }
    }

    private void addInternalServiceTrust(RequestTemplate template) {
        String secret = deployModeProperties.getJwt().getSecret();
        String requestUri = normalizePath(template.path());
        String timestamp = Long.toString(System.currentTimeMillis());

        LoginUser loginUser = SecurityUtils.getSysUser();
        String userId = loginUser == null || loginUser.getId() == null
                ? null : loginUser.getId().toString();
        Long currentTenantId = TenantUtils.getTenantId();
        if (currentTenantId == null && loginUser != null) {
            currentTenantId = loginUser.getTenantId();
        }
        String tenantId = currentTenantId == null ? null : currentTenantId.toString();
        String role = loginUser == null ? null : loginUser.getRole();
        String roles = joinRoles(loginUser == null ? null : loginUser.getRoleFlags());

        String signature = InternalServiceRequestTrust.sign(
                secret, timestamp, template.method(), requestUri, applicationName,
                userId, tenantId, role, roles);
        if (signature == null) {
            throw new IllegalStateException(
                    "无法生成服务间请求签名，请检查应用名称和共享密钥配置");
        }

        clearTrustAndIdentityHeaders(template);
        template.header(HEADER_INTERNAL_SERVICE, applicationName);
        template.header(HEADER_INTERNAL_TIMESTAMP, timestamp);
        template.header(HEADER_INTERNAL_SIGNATURE, signature);
        setHeader(template, HEADER_USER_ID, userId);
        setHeader(template, HEADER_TENANT_ID, tenantId);
        setHeader(template, HEADER_USER_ROLE, role);
        setHeader(template, HEADER_USER_ROLES, roles);
    }

    private void clearTrustAndIdentityHeaders(RequestTemplate template) {
        for (String header : List.of(
                HEADER_INTERNAL_SERVICE, HEADER_INTERNAL_TIMESTAMP, HEADER_INTERNAL_SIGNATURE,
                HEADER_USER_ID, HEADER_TENANT_ID, HEADER_USER_ROLE, HEADER_USER_ROLES)) {
            template.header(header);
        }
    }

    private void setHeader(RequestTemplate template, String name, String value) {
        if (StrUtil.isNotBlank(value)) {
            template.header(name, value);
        }
    }

    private String joinRoles(Collection<String> roles) {
        if (roles == null || roles.isEmpty()) {
            return null;
        }
        return roles.stream()
                .filter(StrUtil::isNotBlank)
                .distinct()
                .reduce((left, right) -> left + "," + right)
                .orElse(null);
    }

    private String normalizePath(String path) {
        if (StrUtil.isBlank(path)) {
            return "/";
        }
        String value = path;
        int queryIndex = value.indexOf('?');
        if (queryIndex >= 0) {
            value = value.substring(0, queryIndex);
        }
        return value.startsWith("/") ? value : "/" + value;
    }
}
