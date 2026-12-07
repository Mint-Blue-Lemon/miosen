package com.eighteenChen.framework.web.service;

import com.eighteenChen.framework.security.api.ApiVersionProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.cloud.client.discovery.simple.SimpleDiscoveryProperties;
import org.springframework.cloud.client.loadbalancer.LoadBalancerProperties;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

import static org.junit.jupiter.api.Assertions.*;

class ApiVersionConfigurationTest {
    @Test void shippedYamlBindsDefaultsAndPreservesLiteralDiscoveryMetadata() throws Exception {
        var environment = new StandardEnvironment();
        var sources = new YamlPropertySourceLoader().load("core", new ClassPathResource("core-common.yml"));
        sources.forEach(environment.getPropertySources()::addLast);
        Binder binder = Binder.get(environment);
        var versions = binder.bind("miosen.api-version", ApiVersionProperties.class).get();
        versions.validate();
        assertEquals(java.util.List.of("1.0.0"), versions.servedVersions());
        var lb = binder.bind("spring.cloud.loadbalancer", LoadBalancerProperties.class).get();
        assertEquals("1.0.0", lb.getApiVersion().getDefaultVersion());
        assertEquals("X-API-Version", lb.getApiVersion().getHeader());
        assertFalse(lb.getApiVersion().isFallbackToAvailableInstances());
        var discovery = binder.bind("spring.cloud.discovery.client.simple", SimpleDiscoveryProperties.class).get();
        assertEquals("1.0.0", discovery.getInstances().get("system").getFirst().getMetadata().get("API_VERSION"));
        var nacos = new YamlPropertySourceLoader().load("nacos", new ClassPathResource("core-nacos.yml"));
        nacos.forEach(environment.getPropertySources()::addFirst);
        var metadata = binder.bind("spring.cloud.nacos.discovery.metadata",
                org.springframework.boot.context.properties.bind.Bindable.mapOf(String.class, String.class)).get();
        assertEquals("1.0.0", metadata.get("API_VERSION"));
    }
}
