package com.eighteenChen.framework.feign.config;

import com.eighteenChen.framework.security.api.ApiVersionProperties;
import com.eighteenChen.framework.security.api.ApiVersions;
import feign.RequestTemplate;
import feign.Target;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.client.loadbalancer.LoadBalancerProperties;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiVersionFeignInterceptorTest {
    @Test void usesTargetServiceVersionRatherThanExternalRequestVersion() {
        var clients = mock(LoadBalancerClientFactory.class);
        var target = new LoadBalancerProperties();
        target.getApiVersion().setDefaultVersion("2.0");
        when(clients.getProperties("auth")).thenReturn(target);
        var interceptor = new ApiVersionFeignInterceptor(new ApiVersionProperties(), clients);
        var request = new MockHttpServletRequest();
        request.addHeader(ApiVersions.HEADER, "3.0");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            var template = new RequestTemplate();
            template.feignTarget(new Target.HardCodedTarget<>(Runnable.class, "auth", "http://auth"));
            interceptor.apply(template);
            assertEquals(java.util.List.of("2.0.0"), java.util.List.copyOf(template.headers().get(ApiVersions.HEADER)));
            template.header(ApiVersions.HEADER, "1.0");
            assertThrows(IllegalArgumentException.class, () -> interceptor.apply(template));
            template.removeHeader(ApiVersions.HEADER);
            template.header(ApiVersions.HEADER, "1.0");
            interceptor.apply(template);
            assertEquals(java.util.List.of("1.0.0"), java.util.List.copyOf(template.headers().get(ApiVersions.HEADER)));
        } finally { RequestContextHolder.resetRequestAttributes(); }
    }
}
