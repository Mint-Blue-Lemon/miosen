package com.eighteenChen.Config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/** 微服务管理端点的补充配置。实例 IP 和端口仍然由 Nacos 注册信息提供。 */
@Data
@Component
@ConfigurationProperties(prefix = "miosen.nacos-monitor")
public class NacosMonitorProperties {

    /** 服务名到 Spring Web 上下文路径的映射，用于未注册上下文元数据的服务。 */
    private Map<String, String> serviceContextPaths = new LinkedHashMap<>();

    public String contextPathFor(String serviceName) {
        if (serviceName == null || serviceName.isBlank()) return null;
        String contextPath = serviceContextPaths.get(serviceName);
        if (contextPath != null) return contextPath;
        contextPath = serviceContextPaths.get(serviceName.toLowerCase(Locale.ROOT));
        if (contextPath != null) return contextPath;
        int separator = serviceName.indexOf("@@");
        if (separator < 0 || separator == serviceName.length() - 2) return null;
        String normalizedName = serviceName.substring(separator + 2).toLowerCase(Locale.ROOT);
        return serviceContextPaths.get(normalizedName);
    }
}
