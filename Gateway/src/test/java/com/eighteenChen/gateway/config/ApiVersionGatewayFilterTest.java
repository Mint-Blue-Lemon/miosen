package com.eighteenChen.gateway.config;

import com.eighteenChen.framework.security.api.ApiVersionProperties;
import com.eighteenChen.framework.security.api.ApiVersions;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.*;
import org.springframework.cloud.loadbalancer.core.ReactiveApiVersionServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.accept.ApiVersionParser;
import org.springframework.web.accept.SemanticApiVersionParser;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiVersionGatewayFilterTest {
    @Test void fillsStableDefaultNormalizesExplicitVersionAndRejectsDuplicateHeaders() {
        var filter = new ApiVersionGatewayFilter(new ApiVersionProperties());
        var seen = new AtomicReference<String>();
        filter.filter(MockServerWebExchange.from(MockServerHttpRequest.get("/management/user/login")), exchange -> {
            seen.set(exchange.getRequest().getHeaders().getFirst(ApiVersions.HEADER));
            return Mono.empty();
        }).block();
        assertEquals("1.0.0", seen.get());
        filter.filter(MockServerWebExchange.from(MockServerHttpRequest.get("/fixture").header(ApiVersions.HEADER, "v2")), exchange -> {
            seen.set(exchange.getRequest().getHeaders().getFirst(ApiVersions.HEADER));
            return Mono.empty();
        }).block();
        assertEquals("2.0.0", seen.get());
        var duplicate = MockServerWebExchange.from(MockServerHttpRequest.get("/fixture").header(ApiVersions.HEADER, "1", "2"));
        filter.filter(duplicate, exchange -> { fail("重复版本不得继续进入鉴权或路由"); return Mono.empty(); }).block();
        assertEquals(HttpStatus.BAD_REQUEST, duplicate.getResponse().getStatusCode());
    }

    @Test void nativeReactiveSupplierSeparatesOldAndNewInstancesAndDoesNotFallback() {
        var old = new DefaultServiceInstance("old", "system", "127.0.0.1", 9101, false, Map.of("API_VERSION", "1.0"));
        var next = new DefaultServiceInstance("new", "system", "127.0.0.1", 9102, false, Map.of("API_VERSION", "2.0"));
        var clients = mock(LoadBalancerClientFactory.class);
        var properties = new LoadBalancerProperties();
        properties.getApiVersion().setHeader(ApiVersions.HEADER);
        properties.getApiVersion().setDefaultVersion("1.0.0");
        when(clients.getProperties("system")).thenReturn(properties);
        when(clients.getInstance("system", ApiVersionParser.class)).thenReturn(new SemanticApiVersionParser());
        ServiceInstanceListSupplier discovered = new ServiceInstanceListSupplier() {
            public String getServiceId() { return "system"; }
            public Flux<List<ServiceInstance>> get() { return Flux.just(List.of(old, next)); }
        };
        var supplier = new ReactiveApiVersionServiceInstanceListSupplier(discovered, clients);
        assertEquals(List.of(old), supplier.get().blockFirst());
        assertEquals(List.of(next), supplier.get(request("2.0")).blockFirst());
        assertEquals(List.of(), supplier.get(request("3.0")).blockFirst());
    }

    private DefaultRequest<RequestDataContext> request(String version) {
        return new DefaultRequest<>(new RequestDataContext(new RequestData(MockServerHttpRequest.get("http://system/fixture")
                .header(ApiVersions.HEADER, version).build())));
    }
}
