package com.eighteenChen.framework.web.service;

import com.eighteenChen.framework.security.api.ApiVersions;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.DefaultServiceInstance;
import org.springframework.cloud.client.ServiceInstance;
import org.springframework.cloud.client.loadbalancer.*;
import org.springframework.cloud.loadbalancer.core.BlockingApiVersionServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.core.ServiceInstanceListSupplier;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.web.accept.ApiVersionParser;
import org.springframework.web.accept.SemanticApiVersionParser;
import reactor.core.publisher.Flux;

import java.net.URI;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class NativeApiVersionLoadBalancerTest {
    @Test void nativeFeignSupplierSelectsOnlyMatchingInstancesAndNeverFallsBack() {
        var old = new DefaultServiceInstance("old", "system", "127.0.0.1", 9101, false, Map.of("API_VERSION", "1.0"));
        var next = new DefaultServiceInstance("new", "system", "127.0.0.1", 9102, false, Map.of("API_VERSION", "2.0"));
        var legacy = new DefaultServiceInstance("missing-metadata", "system", "127.0.0.1", 9103, false);
        var clients = mock(LoadBalancerClientFactory.class);
        var properties = new LoadBalancerProperties();
        properties.getApiVersion().setHeader(ApiVersions.HEADER);
        properties.getApiVersion().setDefaultVersion("1.0.0");
        when(clients.getProperties("system")).thenReturn(properties);
        when(clients.getInstance("system", ApiVersionParser.class)).thenReturn(new SemanticApiVersionParser());
        ServiceInstanceListSupplier discovered = new ServiceInstanceListSupplier() {
            public String getServiceId() { return "system"; }
            public Flux<List<ServiceInstance>> get() { return Flux.just(List.of(old, next, legacy)); }
        };
        var supplier = new BlockingApiVersionServiceInstanceListSupplier(discovered, clients);
        assertEquals(List.of(old), supplier.get().blockFirst());
        assertEquals(List.of(next), supplier.get(request("2.0")).blockFirst());
        assertEquals(List.of(old), supplier.get(request(null)).blockFirst());
        assertEquals(List.of(), supplier.get(request("3.0")).blockFirst());
    }

    private DefaultRequest<RequestDataContext> request(String version) {
        var headers = new HttpHeaders();
        if (version != null) headers.set(ApiVersions.HEADER, version);
        return new DefaultRequest<>(new RequestDataContext(new RequestData(HttpMethod.GET,
                URI.create("http://system/fixture"), headers, new org.springframework.util.LinkedMultiValueMap<>(), Map.of())));
    }
}
