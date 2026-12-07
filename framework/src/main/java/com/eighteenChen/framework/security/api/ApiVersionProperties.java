package com.eighteenChen.framework.security.api;

import jakarta.annotation.PostConstruct;
import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Data
@ConfigurationProperties(prefix = "miosen.api-version")
public class ApiVersionProperties {
    private String header = ApiVersions.HEADER;
    private String defaultVersion = ApiVersions.DEFAULT;
    private String instanceVersion = ApiVersions.DEFAULT;
    private List<String> supportedVersions = new ArrayList<>();

    @PostConstruct
    public void validate() {
        if (header == null || !header.matches("[A-Za-z0-9-]+")) {
            throw new IllegalArgumentException("接口版本请求头名称无效");
        }
        defaultVersion = ApiVersions.normalize(defaultVersion);
        instanceVersion = ApiVersions.normalize(instanceVersion);
        supportedVersions = servedVersions();
    }

    public List<String> servedVersions() {
        return (supportedVersions == null || supportedVersions.isEmpty()
                ? List.of(instanceVersion) : supportedVersions).stream()
                .map(ApiVersions::normalize).distinct().sorted(ApiVersions::compare).toList();
    }
}
