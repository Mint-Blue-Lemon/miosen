package com.eighteenChen.framework.feign.config;

import com.eighteenChen.framework.security.api.ApiVersionProperties;
import com.eighteenChen.framework.security.api.ApiVersions;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.cloud.loadbalancer.support.LoadBalancerClientFactory;
import org.springframework.stereotype.Component;

@Component
@EnableConfigurationProperties(ApiVersionProperties.class)
public class ApiVersionFeignInterceptor implements RequestInterceptor {
    private final ApiVersionProperties properties;
    private final LoadBalancerClientFactory clients;

    public ApiVersionFeignInterceptor(ApiVersionProperties properties, LoadBalancerClientFactory clients) {
        this.properties = properties;
        this.clients = clients;
    }

    @Override
    public void apply(RequestTemplate template) {
        String defaultVersion = properties.getDefaultVersion();
        if (template.feignTarget() != null) {
            var clientProperties = clients.getProperties(template.feignTarget().name());
            if (clientProperties != null && clientProperties.getApiVersion().getDefaultVersion() != null) {
                defaultVersion = clientProperties.getApiVersion().getDefaultVersion();
            }
        }
        // 使用目标服务的版本约定，不转发外部请求所属服务的版本。
        String version = ApiVersions.resolve(template.headers().get(properties.getHeader()), defaultVersion);
        template.removeHeader(properties.getHeader());
        template.header(properties.getHeader(), version);
    }
}
