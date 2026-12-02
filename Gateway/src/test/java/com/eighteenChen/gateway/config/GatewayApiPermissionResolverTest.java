package com.eighteenChen.gateway.config;

import com.eighteenChen.framework.security.api.ApiAccessPolicyCache;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.cloud.gateway.config.GatewayProperties;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.ReactiveHashOperations;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import java.io.IOException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GatewayApiPermissionResolverTest {

    @Test
    void shippedOssRoutePreservesLiteralMetadataKeys() throws IOException {
        var sources = new YamlPropertySourceLoader().load("gateway", new ClassPathResource("application.yml"));
        var properties = new Binder(ConfigurationPropertySources.from(sources))
                .bind("spring.cloud.gateway.server.webflux", GatewayProperties.class).get();
        var route = properties.getRoutes().stream().filter(r -> "system-oss".equals(r.getId()))
                .findFirst().orElseThrow();

        assertEquals("auth", route.getMetadata().get(GatewayApiPermissionResolver.SERVICE_NAME_METADATA));
        assertEquals("/common/oss/policy", GatewayApiPermissionResolver.resolveDownstreamPath(
                "/management/oss/policy", route.getMetadata()));
    }

    @Test
    void routeMetadataMapsExternalPathToDownstreamPath() {
        Map<String, Object> metadata = Map.of(
                GatewayApiPermissionResolver.EXTERNAL_PATH_PREFIX_METADATA, "/management/oss/",
                GatewayApiPermissionResolver.DOWNSTREAM_PATH_PREFIX_METADATA, "common/oss");

        assertEquals("/common/oss/file/avatar.png",
                GatewayApiPermissionResolver.resolveDownstreamPath(
                        "/management/oss/file/avatar.png", metadata));
    }

    @Test
    void routeMetadataMapsThePrefixItself() {
        Map<String, Object> metadata = Map.of(
                GatewayApiPermissionResolver.EXTERNAL_PATH_PREFIX_METADATA, "/management/oss",
                GatewayApiPermissionResolver.DOWNSTREAM_PATH_PREFIX_METADATA, "/common/oss");

        assertEquals("/common/oss",
                GatewayApiPermissionResolver.resolveDownstreamPath("/management/oss", metadata));
    }

    @Test
    void missingOrUnmatchedMetadataLeavesPathUnchanged() {
        assertEquals("/management/user/1",
                GatewayApiPermissionResolver.resolveDownstreamPath(
                        "/management/user/1", Map.of(
                                GatewayApiPermissionResolver.EXTERNAL_PATH_PREFIX_METADATA, "/management/oss",
                                GatewayApiPermissionResolver.DOWNSTREAM_PATH_PREFIX_METADATA, "/common/oss")));
        assertEquals("/management/oss/file",
                GatewayApiPermissionResolver.resolveDownstreamPath("/management/oss/file", Map.of()));
    }

    @Test
    void redisFailureIsReturnedAsPolicyUnavailable() {
        ReactiveStringRedisTemplate redisTemplate = mock(ReactiveStringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ReactiveHashOperations<String, String, String> hashOperations = mock(ReactiveHashOperations.class);
        when(redisTemplate.<String, String>opsForHash()).thenReturn(hashOperations);
        when(hashOperations.multiGet(eq(ApiAccessPolicyCache.indexKey("auth")), anyList()))
                .thenReturn(reactor.core.publisher.Mono.error(new IllegalStateException("Redis unavailable")));

        Route route = mock(Route.class);
        when(route.getUri()).thenReturn(java.net.URI.create("lb://auth"));
        when(route.getMetadata()).thenReturn(Map.of());
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/common/oss/file").build());
        exchange.getAttributes().put(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR, route);

        GatewayApiPermissionResolver resolver = new GatewayApiPermissionResolver(redisTemplate, "2s");

        assertThrows(GatewayApiPermissionResolver.ApiPolicyUnavailableException.class,
                () -> resolver.resolve(exchange).block());
    }
}
