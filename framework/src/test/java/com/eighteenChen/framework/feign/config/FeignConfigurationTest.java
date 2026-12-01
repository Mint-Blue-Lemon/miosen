package com.eighteenChen.framework.feign.config;

import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.auth.DeployModeProperties;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.security.gateway.InternalServiceRequestTrust;
import com.eighteenChen.framework.security.token.JwtAuthenticationToken;
import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FeignConfigurationTest {

    private static final String TEST_SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";

    @AfterEach
    void clearContexts() {
        SecurityContextHolder.clearContext();
        TenantUtils.clear();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void gatewayModeSignsAnonymousInternalRequestWithoutServletContext() {
        FeignConfiguration configuration = new FeignConfiguration(gatewayProperties(), "system");
        RequestTemplate template = template("POST", "/common/auth/login");

        configuration.apply(template);

        String timestamp = firstHeader(template, FeignConfiguration.HEADER_INTERNAL_TIMESTAMP);
        String signature = firstHeader(template, FeignConfiguration.HEADER_INTERNAL_SIGNATURE);
        assertEquals("system", firstHeader(template, FeignConfiguration.HEADER_INTERNAL_SERVICE));
        assertNotNull(timestamp);
        assertTrue(InternalServiceRequestTrust.verify(
                TEST_SECRET, timestamp, signature, "POST", "/common/auth/login", "system",
                null, null, null, null));
        assertNull(firstHeader(template, FeignConfiguration.HEADER_USER_ID));
        assertNull(firstHeader(template, FeignConfiguration.HEADER_TENANT_ID));
    }

    @Test
    void gatewayModeSignsIdentityFromAuthenticatedContext() {
        LoginUser loginUser = new LoginUser();
        loginUser.setId(100L);
        loginUser.setTenantId(31L);
        loginUser.setRole("ROLE_ADMIN");
        loginUser.setRoleFlags(List.of("ROLE_ADMIN", "ROLE_USER"));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(
                100L, "ROLE_ADMIN", "ROLE_ADMIN,ROLE_USER", loginUser));
        TenantUtils.setTenantId(31L);

        FeignConfiguration configuration = new FeignConfiguration(gatewayProperties(), "system");
        RequestTemplate template = template("GET", "/secure");
        configuration.apply(template);

        String timestamp = firstHeader(template, FeignConfiguration.HEADER_INTERNAL_TIMESTAMP);
        String signature = firstHeader(template, FeignConfiguration.HEADER_INTERNAL_SIGNATURE);
        assertEquals("100", firstHeader(template, FeignConfiguration.HEADER_USER_ID));
        assertEquals("31", firstHeader(template, FeignConfiguration.HEADER_TENANT_ID));
        assertEquals("ROLE_ADMIN", firstHeader(template, FeignConfiguration.HEADER_USER_ROLE));
        assertEquals("ROLE_ADMIN,ROLE_USER", firstHeader(template, FeignConfiguration.HEADER_USER_ROLES));
        assertTrue(InternalServiceRequestTrust.verify(
                TEST_SECRET, timestamp, signature, "GET", "/secure", "system",
                "100", "31", "ROLE_ADMIN", "ROLE_ADMIN,ROLE_USER"));
    }

    @Test
    void standaloneModeSignsInternalRequestWhenSharedSecretIsConfigured() {
        DeployModeProperties properties = gatewayProperties();
        properties.setMode("standalone");
        FeignConfiguration configuration = new FeignConfiguration(properties, "system");
        RequestTemplate template = template("GET", "/secure");

        configuration.apply(template);

        String timestamp = firstHeader(template, FeignConfiguration.HEADER_INTERNAL_TIMESTAMP);
        String signature = firstHeader(template, FeignConfiguration.HEADER_INTERNAL_SIGNATURE);
        assertEquals("system", firstHeader(template, FeignConfiguration.HEADER_INTERNAL_SERVICE));
        assertTrue(InternalServiceRequestTrust.verify(
                TEST_SECRET, timestamp, signature, "GET", "/secure", "system",
                null, null, null, null));
    }

    @Test
    void standaloneModeWithoutSharedSecretKeepsLegacyHeaderForwardingMode() {
        DeployModeProperties properties = new DeployModeProperties();
        properties.setMode("standalone");
        properties.getJwt().setSecret(null);
        FeignConfiguration configuration = new FeignConfiguration(properties, "system");
        RequestTemplate template = template("GET", "/secure");

        configuration.apply(template);

        assertFalse(template.headers().containsKey(FeignConfiguration.HEADER_INTERNAL_SERVICE));
        assertFalse(template.headers().containsKey(FeignConfiguration.HEADER_INTERNAL_SIGNATURE));
    }

    @Test
    void gatewayModeFailsFastWithoutSharedSecret() {
        DeployModeProperties properties = new DeployModeProperties();
        properties.setMode("gateway");
        properties.getJwt().setSecret(null);

        assertThrows(IllegalStateException.class,
                () -> new FeignConfiguration(properties, "system"));
    }

    private DeployModeProperties gatewayProperties() {
        DeployModeProperties properties = new DeployModeProperties();
        properties.setMode("gateway");
        properties.getJwt().setSecret(TEST_SECRET);
        return properties;
    }

    private RequestTemplate template(String method, String uri) {
        RequestTemplate template = new RequestTemplate();
        template.method(method);
        template.uri(uri);
        return template;
    }

    private String firstHeader(RequestTemplate template, String name) {
        Collection<String> values = template.headers().get(name);
        return values == null || values.isEmpty() ? null : values.iterator().next();
    }
}
