package com.eighteenChen.framework.security.filter;

import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.common.redis.LoginUserSessionCodec;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.security.context.InternalServiceRequestContext;
import com.eighteenChen.framework.security.gateway.GatewayRequestTrust;
import com.eighteenChen.framework.security.gateway.InternalServiceRequestTrust;
import com.eighteenChen.framework.web.service.ApiSyncService;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class JwtAuthenticationFilterTenantTest {

    private static final String TEST_SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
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

    @AfterEach
    void clearContexts() {
        TenantUtils.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void tenantlessGatewayIdentityIsAcceptedWhenIsolationIsDisabled() throws Exception {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(false);
        JwtAuthenticationFilter filter = createGatewayFilter(properties);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure",
                gatewayHeaders("/secure", Map.of(HEADER_USER_ID, "100")),
                (request, servletResponse) -> {
                    invoked.set(true);
                    assertEquals(100L, SecurityUtils.getUserId());
                    assertNull(TenantUtils.getTenantId());
                });

        assertTrue(invoked.get());
        assertEquals(200, response.getStatus());
    }

    @Test
    void tenantlessGatewayIdentityIsRejectedWhenIsolationIsEnabled() throws Exception {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        JwtAuthenticationFilter filter = createGatewayFilter(properties);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure",
                gatewayHeaders("/secure", Map.of(HEADER_USER_ID, "100")),
                (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void validGatewayIdentityPopulatesAndThenClearsSecurityContext() throws Exception {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        JwtAuthenticationFilter filter = createGatewayFilter(properties);

        MockHttpServletResponse response = invoke(filter, "", "/secure", gatewayHeaders("/secure", Map.of(
                HEADER_USER_ID, "100",
                HEADER_USER_ROLE, "ROLE_ADMIN",
                HEADER_USER_ROLES, "ROLE_ADMIN,ROLE_USER",
                HEADER_TENANT_ID, "31"
        )), (request, servletResponse) -> {
            assertEquals(100L, SecurityUtils.getUserId());
            assertEquals("ROLE_ADMIN", SecurityUtils.getRole());
            assertEquals(List.of("ROLE_ADMIN", "ROLE_USER"), SecurityUtils.getSysUser().getRoleFlags());
            assertEquals(31L, TenantUtils.getTenantId());
        });

        assertEquals(200, response.getStatus());
        assertNull(TenantUtils.getTenantId());
        assertNull(SecurityContextHolder.getContext().getAuthentication());
    }

    @Test
    void gatewayModeTrustsInjectedIdentityWithoutRevalidatingOriginalToken() throws Exception {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(false);
        JwtAuthenticationFilter filter = createGatewayFilter(properties);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure", gatewayHeaders("/secure", Map.of(
                HEADER_USER_ID, "100",
                HEADER_ORIGINAL_TOKEN, "not-a-jwt"
        )), (request, servletResponse) -> invoked.set(true));

        assertTrue(invoked.get());
        assertEquals(200, response.getStatus());
    }

    @Test
    void gatewayModeRejectsSignedIdentityWhenUserSessionIsMissing() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createGatewayFilter(properties, false);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure",
                gatewayHeaders("/secure", Map.of(HEADER_USER_ID, "100")),
                (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void gatewayPublicRequestsWithContextPathContinueFilterChain() throws Exception {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        JwtAuthenticationFilter filter = createGatewayFilter(properties);

        for (String servletPath : List.of("/user/login", "/social/providers")) {
            AtomicBoolean invoked = new AtomicBoolean();
            String requestUri = "/management" + servletPath;
            MockHttpServletResponse response = invoke(filter, "/management", servletPath,
                    gatewayHeaders(requestUri, Map.of()),
                    (request, servletResponse) -> invoked.set(true));

            assertTrue(invoked.get(), servletPath);
            assertEquals(200, response.getStatus(), servletPath);
        }
    }

    @Test
    void gatewayModeRejectsDirectRequestWithoutGatewayMarker() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createGatewayFilter(properties);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure", Map.of(),
                (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void gatewayModeAllowsDirectHealthProbeOnly() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createGatewayFilter(properties);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "/management", "/actuator/health/readiness", Map.of(),
                (request, servletResponse) -> invoked.set(true));

        assertTrue(invoked.get());
        assertEquals(200, response.getStatus());
    }

    @Test
    void gatewayModeDoesNotAllowDirectHealthMutation() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createGatewayFilter(properties);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invokeWithMethod(
                filter, "POST", "/management", "/actuator/health", Map.of(),
                (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void gatewayModeRejectsForgedMarkerWithoutSignature() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createGatewayFilter(properties);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure",
                Map.of(HEADER_GATEWAY_REQUEST, "true"),
                (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void gatewayModeRejectsIdentityHeaderChangedAfterSigning() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createGatewayFilter(properties);
        Map<String, String> headers = gatewayHeaders("/secure", Map.of(HEADER_USER_ID, "100"));
        headers.put(HEADER_USER_ID, "101");
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure", headers,
                (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void gatewayModeRejectsSignatureReplayedForDifferentPath() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createGatewayFilter(properties);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure",
                gatewayHeaders("/management/user/login", Map.of()),
                (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void gatewayModeAcceptsSignedAnonymousInternalLoginRequest() throws Exception {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        JwtAuthenticationFilter filter = createGatewayFilter(properties);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invokeWithMethod(
                filter, "POST", "", "/common/auth/login",
                internalHeaders("POST", "/common/auth/login", "system", Map.of()),
                (request, servletResponse) -> invoked.set(true));

        assertTrue(invoked.get());
        assertEquals(200, response.getStatus());
    }

    @Test
    void gatewayModeAcceptsSignedInternalIdentity() throws Exception {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        JwtAuthenticationFilter filter = createGatewayFilter(properties);

        MockHttpServletResponse response = invoke(filter, "", "/secure", internalHeaders(
                "GET", "/secure", "system", Map.of(
                        HEADER_USER_ID, "100",
                        HEADER_USER_ROLE, "ROLE_ADMIN",
                        HEADER_USER_ROLES, "ROLE_ADMIN,ROLE_USER",
                        HEADER_TENANT_ID, "31")),
                (request, servletResponse) -> {
                    assertEquals(100L, SecurityUtils.getUserId());
                    assertEquals("ROLE_ADMIN", SecurityUtils.getRole());
                    assertEquals(31L, TenantUtils.getTenantId());
                });

        assertEquals(200, response.getStatus());
    }

    @Test
    void gatewayModeRejectsUnsignedInternalServiceMarker() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createGatewayFilter(properties);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure",
                Map.of(HEADER_INTERNAL_SERVICE, "system"),
                (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void gatewayModeRejectsInternalSignatureAfterSourceIsChanged() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createGatewayFilter(properties);
        Map<String, String> headers = internalHeaders("GET", "/secure", "system", Map.of());
        headers.put(HEADER_INTERNAL_SERVICE, "auth");
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure", headers,
                (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void standaloneModeAcceptsValidInternalServiceSignature() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createStandaloneFilter(properties, 0);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure",
                internalHeaders("GET", "/secure", "system", Map.of()),
                (request, servletResponse) -> {
                    invoked.set(true);
                    assertEquals(Boolean.TRUE,
                            request.getAttribute(InternalServiceRequestContext.TRUSTED_ATTRIBUTE));
                    assertEquals("system",
                            request.getAttribute(InternalServiceRequestContext.SOURCE_SERVICE_ATTRIBUTE));
                });

        assertTrue(invoked.get());
        assertEquals(200, response.getStatus());
    }

    @Test
    void integratedHttpRejectsEvenAValidInternalServiceSignature() throws Exception {
        JwtAuthenticationFilter filter = createStandaloneFilter(new TenantProperties(), 2);
        ReflectionTestUtils.setField(filter, "integrated", true);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure",
                internalHeaders("GET", "/secure", "system", Map.of()),
                (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void anonymousInternalRequestPropagatesSignedTenantContext() throws Exception {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        JwtAuthenticationFilter filter = createStandaloneFilter(properties, 0);

        MockHttpServletResponse response = invoke(filter, "", "/secure",
                internalHeaders("GET", "/secure", "system", Map.of(HEADER_TENANT_ID, "31")),
                (request, servletResponse) -> assertEquals(31L, TenantUtils.getTenantId()));

        assertEquals(200, response.getStatus());
        assertNull(TenantUtils.getTenantId());
    }

    @Test
    void standaloneModeRejectsInvalidInternalServiceSignature() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createStandaloneFilter(properties, 0);
        Map<String, String> headers = internalHeaders("GET", "/secure", "system", Map.of());
        headers.put(HEADER_INTERNAL_SIGNATURE, "invalid-signature");
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure", headers,
                (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void standaloneProtectedRequestWithoutTokenIsStillRejected() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createStandaloneFilter(properties, 0);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/secure", Map.of(),
                (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(401, response.getStatus());
    }

    @Test
    void standalonePublicRequestMatchesFullUriWithContextPath() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createStandaloneFilter(properties, 2);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "/management", "/user/login", Map.of(),
                (request, servletResponse) -> invoked.set(true));

        assertTrue(invoked.get());
        assertEquals(200, response.getStatus());
    }

    @Test
    void standaloneModeRejectsUnregisteredApi() throws Exception {
        TenantProperties properties = new TenantProperties();
        JwtAuthenticationFilter filter = createStandaloneFilter(properties,
                com.eighteenChen.framework.security.api.ApiAccessPolicyCache.POLICY_DISABLED);
        AtomicBoolean invoked = new AtomicBoolean();

        MockHttpServletResponse response = invoke(filter, "", "/not-registered",
                Map.of(), (request, servletResponse) -> invoked.set(true));

        assertFalse(invoked.get());
        assertEquals(403, response.getStatus());
    }

    private JwtAuthenticationFilter createGatewayFilter(TenantProperties properties) {
        return createGatewayFilter(properties, true);
    }

    private JwtAuthenticationFilter createGatewayFilter(TenantProperties properties, boolean withSession) {
        RedisUtils redisUtils = mock(RedisUtils.class);
        if (withSession) {
            LoginUser cachedUser = new LoginUser();
            cachedUser.setId(100L);
            cachedUser.setUsername("test-user");
            when(redisUtils.get(RedisKeys.user(100L))).thenReturn(LoginUserSessionCodec.encode(cachedUser));
        }
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
                redisUtils, mock(ApiSyncService.class), "gateway", properties);
        ReflectionTestUtils.setField(filter, "secret", TEST_SECRET);
        return filter;
    }

    private JwtAuthenticationFilter createStandaloneFilter(TenantProperties properties, int policy) {
        ApiSyncService apiSyncService = mock(ApiSyncService.class);
        when(apiSyncService.getPermType(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString())).thenReturn(policy);
        JwtAuthenticationFilter filter = new JwtAuthenticationFilter(
                mock(RedisUtils.class), apiSyncService, "standalone", properties);
        ReflectionTestUtils.setField(filter, "secret", TEST_SECRET);
        return filter;
    }

    private Map<String, String> gatewayHeaders(String requestUri, Map<String, String> identityHeaders) {
        Map<String, String> headers = new HashMap<>(identityHeaders);
        String timestamp = Long.toString(System.currentTimeMillis());
        String signature = GatewayRequestTrust.sign(
                TEST_SECRET, timestamp, "GET", requestUri,
                headers.get(HEADER_USER_ID),
                headers.get(HEADER_TENANT_ID),
                headers.get(HEADER_USER_ROLE),
                headers.get(HEADER_USER_ROLES));
        headers.put(HEADER_GATEWAY_REQUEST, "true");
        headers.put(HEADER_GATEWAY_TIMESTAMP, timestamp);
        headers.put(HEADER_GATEWAY_SIGNATURE, signature);
        return headers;
    }

    private Map<String, String> internalHeaders(
            String method, String requestUri, String sourceService, Map<String, String> identityHeaders) {
        Map<String, String> headers = new HashMap<>(identityHeaders);
        String timestamp = Long.toString(System.currentTimeMillis());
        String signature = InternalServiceRequestTrust.sign(
                TEST_SECRET, timestamp, method, requestUri, sourceService,
                headers.get(HEADER_USER_ID),
                headers.get(HEADER_TENANT_ID),
                headers.get(HEADER_USER_ROLE),
                headers.get(HEADER_USER_ROLES));
        headers.put(HEADER_INTERNAL_SERVICE, sourceService);
        headers.put(HEADER_INTERNAL_TIMESTAMP, timestamp);
        headers.put(HEADER_INTERNAL_SIGNATURE, signature);
        return headers;
    }

    private MockHttpServletResponse invoke(
            JwtAuthenticationFilter filter, String contextPath, String servletPath,
            Map<String, String> headers, FilterChain chain) throws Exception {
        return invokeWithMethod(filter, "GET", contextPath, servletPath, headers, chain);
    }

    private MockHttpServletResponse invokeWithMethod(
            JwtAuthenticationFilter filter, String method, String contextPath, String servletPath,
            Map<String, String> headers, FilterChain chain) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setMethod(method);
        request.setContextPath(contextPath);
        request.setServletPath(servletPath);
        request.setRequestURI(contextPath + servletPath);
        headers.forEach(request::addHeader);

        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, chain);
        return response;
    }
}
