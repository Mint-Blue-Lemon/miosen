package com.eighteenChen.framework.web.config;

import com.eighteenChen.framework.security.api.ApiVersionProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ApiVersionConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ApiVersionProperties.class)
public class ApiVersionWebConfiguration implements WebMvcConfigurer {
    private final ApiVersionProperties properties;

    public ApiVersionWebConfiguration(ApiVersionProperties properties,
            @Value("${spring.cloud.nacos.discovery.enabled:false}") boolean nacosEnabled) {
        this.properties = properties;
        if (nacosEnabled && !properties.servedVersions().equals(java.util.List.of(properties.getInstanceVersion()))) {
            throw new IllegalArgumentException("Nacos 实例只能声明一个 API_VERSION，多版本请分别部署实例");
        }
    }

    @Override
    public void configureApiVersioning(ApiVersionConfigurer configurer) {
        var versions = properties.servedVersions();
        configurer.useRequestHeader(properties.getHeader()).detectSupportedVersions(false)
                .addSupportedVersions(versions.toArray(String[]::new));
        if (versions.contains(properties.getDefaultVersion())) {
            configurer.setDefaultVersion(properties.getDefaultVersion()).setVersionRequired(false);
        } else {
            configurer.setVersionRequired(true);
        }
    }
}
