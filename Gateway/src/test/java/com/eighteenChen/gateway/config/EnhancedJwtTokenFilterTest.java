package com.eighteenChen.gateway.config;

import com.eighteenChen.framework.security.gateway.GatewayRequestTrust;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EnhancedJwtTokenFilterTest {

    private static final String TEST_SECRET = "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=";
    private static final String HEADER_GATEWAY_REQUEST = "X-Gateway-Request";
    private static final String HEADER_GATEWAY_TIMESTAMP = "X-Gateway-Timestamp";
    private static final String HEADER_GATEWAY_SIGNATURE = "X-Gateway-Signature";
    private static final String HEADER_INTERNAL_SERVICE = "X-Internal-Service";
    private static final String HEADER_INTERNAL_TIMESTAMP = "X-Internal-Timestamp";
    private static final String HEADER_INTERNAL_SIGNATURE = "X-Internal-Signature";
    private static final String HEADER_USER_ID = "X-User-Id";
    private static final String HEADER_USER_ROLE = "X-User-Role";
    private static final String HEADER_USER_ROLES = "X-User-Roles";
    private static final String HEADER_TENANT_ID = "X-Tenant-Id";

    @Test
    void publicRequestGetsSignedGatewayTrustAndUntrustedIdentityHeadersAreRemoved() {
        EnhancedJwtTokenFilter filter = new EnhancedJwtTokenFilter();
        ReflectionTestUtils.setField(filter, "gatewayTrustSecret", TEST_SECRET);
        ReflectionTestUtils.setField(filter, "apiPermissionResolver", policyResolver(2));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/management/user/login")
                        .header(HEADER_GATEWAY_REQUEST, "spoofed")
                        .header(HEADER_GATEWAY_TIMESTAMP, "1")
                        .header(HEADER_GATEWAY_SIGNATURE, "spoofed-signature")
                        .header(HEADER_INTERNAL_SERVICE, "system")
                        .header(HEADER_INTERNAL_TIMESTAMP, "1")
                        .header(HEADER_INTERNAL_SIGNATURE, "spoofed-internal-signature")
                        .header(HEADER_USER_ID, "999")
                        .header(HEADER_USER_ROLE, "ROLE_ADMIN")
                        .header(HEADER_USER_ROLES, "ROLE_ADMIN")
                        .header(HEADER_TENANT_ID, "88")
                        .build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

        filter.filter(exchange, filteredExchange -> {
            forwarded.set(filteredExchange);
            return Mono.empty();
        }).block();

        HttpHeaders headers = forwarded.get().getRequest().getHeaders();
        String timestamp = headers.getFirst(HEADER_GATEWAY_TIMESTAMP);
        String signature = headers.getFirst(HEADER_GATEWAY_SIGNATURE);
        assertEquals("true", headers.getFirst(HEADER_GATEWAY_REQUEST));
        assertNotNull(timestamp);
        assertNotEquals("1", timestamp);
        assertNotNull(signature);
        assertNotEquals("spoofed-signature", signature);
        assertNull(headers.getFirst(HEADER_INTERNAL_SERVICE));
        assertNull(headers.getFirst(HEADER_INTERNAL_TIMESTAMP));
        assertNull(headers.getFirst(HEADER_INTERNAL_SIGNATURE));
        assertNull(headers.getFirst(HEADER_USER_ID));
        assertNull(headers.getFirst(HEADER_USER_ROLE));
        assertNull(headers.getFirst(HEADER_USER_ROLES));
        assertNull(headers.getFirst(HEADER_TENANT_ID));
        assertTrue(GatewayRequestTrust.verify(
                TEST_SECRET, timestamp, signature, "GET", "/management/user/login",
                null, null, null, null));
    }

    @Test
    void healthRequestDoesNotRequireTokenOrGatewaySecret() {
        EnhancedJwtTokenFilter filter = new EnhancedJwtTokenFilter();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/actuator/health/readiness").build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

        filter.filter(exchange, filteredExchange -> {
            forwarded.set(filteredExchange);
            return Mono.empty();
        }).block();

        assertNotNull(forwarded.get());
        assertNull(forwarded.get().getRequest().getHeaders().getFirst(HEADER_GATEWAY_REQUEST));
    }

    @Test
    void healthMutationStillRequiresAuthentication() {
        EnhancedJwtTokenFilter filter = new EnhancedJwtTokenFilter();
        ReflectionTestUtils.setField(filter, "apiPermissionResolver", policyResolver(0));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.post("/actuator/health").build());
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.filter(exchange, filteredExchange -> {
            forwarded.set(true);
            return Mono.empty();
        }).block();

        assertFalse(forwarded.get());
        assertEquals(401, exchange.getResponse().getStatusCode().value());
    }

    @Test
    void loginConfigPublicnessComesFromApiPolicy() {
        EnhancedJwtTokenFilter filter = new EnhancedJwtTokenFilter();
        ReflectionTestUtils.setField(filter, "gatewayTrustSecret", TEST_SECRET);
        ReflectionTestUtils.setField(filter, "apiPermissionResolver", policyResolver(2));
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/management/user/login/config").build());
        AtomicBoolean forwarded = new AtomicBoolean();

        filter.filter(exchange, filteredExchange -> {
            forwarded.set(true);
            return Mono.empty();
        }).block();

        assertTrue(forwarded.get());
    }

    private GatewayApiPermissionResolver policyResolver(int policy) {
        GatewayApiPermissionResolver resolver = mock(GatewayApiPermissionResolver.class);
        when(resolver.resolve(any())).thenReturn(Mono.just(policy));
        return resolver;
    }

    @Test
    void signsOssRequestWithTheRewrittenDownstreamPath() {
        Map<String, Object> metadata = Map.of(
                GatewayApiPermissionResolver.EXTERNAL_PATH_PREFIX_METADATA, "/management/oss",
                GatewayApiPermissionResolver.DOWNSTREAM_PATH_PREFIX_METADATA, "/common/oss");
        assertEquals("/common/oss", GatewayApiPermissionResolver.resolveDownstreamPath(
                "/management/oss", metadata));
        assertEquals("/common/oss/file/1", GatewayApiPermissionResolver.resolveDownstreamPath(
                "/management/oss/file/1", metadata));
        assertEquals("/management/user/page", GatewayApiPermissionResolver.resolveDownstreamPath(
                "/management/user/page", metadata));
    }

    @Test
    void protectedPreflightRequestGetsGatewayTrustWithoutUserToken() {
        EnhancedJwtTokenFilter filter = new EnhancedJwtTokenFilter();
        ReflectionTestUtils.setField(filter, "gatewayTrustSecret", TEST_SECRET);
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.options("/management/user/page")
                        .header("Origin", "http://127.0.0.1:18080")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization,content-type")
                        .build());
        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();

        filter.filter(exchange, filteredExchange -> {
            forwarded.set(filteredExchange);
            return Mono.empty();
        }).block();

        assertNotNull(forwarded.get());
        HttpHeaders headers = forwarded.get().getRequest().getHeaders();
        assertEquals("true", headers.getFirst(HEADER_GATEWAY_REQUEST));
        assertTrue(GatewayRequestTrust.verify(
                TEST_SECRET,
                headers.getFirst(HEADER_GATEWAY_TIMESTAMP),
                headers.getFirst(HEADER_GATEWAY_SIGNATURE),
                "OPTIONS",
                "/management/user/page",
                null,
                null,
                null,
                null));
    }
}
