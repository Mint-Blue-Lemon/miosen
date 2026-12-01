package com.eighteenChen.service;

import com.alibaba.cloud.nacos.NacosDiscoveryProperties;
import com.alibaba.cloud.nacos.NacosServiceManager;
import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.api.naming.pojo.Instance;
import com.alibaba.nacos.api.naming.pojo.ListView;
import com.eighteenChen.Config.NacosMonitorProperties;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 微服务运行状态查询服务。
 *
 * <p>服务注册中心只是运行数据来源，查询失败时降级为空结果，不影响 system 服务本身启动和本机 JVM 指标接口。</p>
 */
@Slf4j
@Service
public class ServerMonitorService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 200;
    private static final int ACTUATOR_CONCURRENCY = 8;
    private static final Duration ACTUATOR_TIMEOUT = Duration.ofSeconds(3);
    private static final List<String> METADATA_ALLOW_LIST = List.of(
            "management.address",
            "management.port",
            "management.context-path",
            "server.servlet.context-path",
            "management.scheme",
            "version",
            "preserved.register.source");

    private final ObjectProvider<NacosServiceManager> serviceManagerProvider;
    private final ObjectProvider<NacosDiscoveryProperties> discoveryPropertiesProvider;
    private final NacosMonitorProperties monitorProperties;
    private final NacosConsoleClient nacosConsoleClient;
    private final HttpClient httpClient;
    private final ExecutorService actuatorExecutor = Executors.newFixedThreadPool(
            ACTUATOR_CONCURRENCY,
            Thread.ofPlatform().daemon().name("server-monitor-actuator-", 0).factory());

    public ServerMonitorService(ObjectProvider<NacosServiceManager> serviceManagerProvider,
                                ObjectProvider<NacosDiscoveryProperties> discoveryPropertiesProvider,
                                NacosMonitorProperties monitorProperties,
                                NacosConsoleClient nacosConsoleClient) {
        this.serviceManagerProvider = serviceManagerProvider;
        this.discoveryPropertiesProvider = discoveryPropertiesProvider;
        this.monitorProperties = monitorProperties;
        this.nacosConsoleClient = nacosConsoleClient;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(ACTUATOR_TIMEOUT)
                .build();
    }

    public Map<String, Object> services(int pageNo, int pageSize) {
        int normalizedPageNo = Math.max(1, pageNo);
        int normalizedPageSize = normalizePageSize(pageSize);
        Map<String, Object> result = page(normalizedPageNo, normalizedPageSize);
        try {
            NacosConsoleClient.ServicePage servicePage = listServices(normalizedPageNo, normalizedPageSize);
            List<Map<String, Object>> services = new ArrayList<>();
            for (NacosConsoleClient.ServiceRef serviceRef : servicePage.services()) {
                services.add(serviceSummary(serviceRef));
            }
            result.put("available", true);
            result.put("message", servicePage.message());
            result.put("total", servicePage.total());
            result.put("services", services);
        } catch (Exception exception) {
            result.put("available", false);
            result.put("message", "Nacos 服务发现暂不可用，请检查注册中心连接");
            result.put("total", 0);
            result.put("services", List.of());
        }
        return result;
    }

    public Map<String, Object> instances(String serviceName, String groupName,
                                         int pageNo, int pageSize) {
        int normalizedPageNo = Math.max(1, pageNo);
        int normalizedPageSize = normalizePageSize(pageSize);
        Map<String, Object> result = page(normalizedPageNo, normalizedPageSize);
        String normalizedServiceName = value(serviceName);
        if (normalizedServiceName == null) {
            result.put("available", false);
            result.put("message", "服务名称不能为空");
            result.put("total", 0);
            result.put("instances", List.of());
            return result;
        }

        try {
            NacosDiscoveryProperties properties = discoveryProperties();
            String normalizedGroup = blank(groupName) ? defaultGroup(properties) : groupName.trim();
            // 注册名大小写可能与调用方不一致（如 Gateway / Messaging），先纠正为真实注册名。
            String resolvedServiceName = nacosConsoleClient.resolveServiceName(normalizedServiceName);
            List<Instance> allInstances = namingService().getAllInstances(resolvedServiceName, normalizedGroup);
            List<Instance> sortedInstances = allInstances == null ? List.of() : allInstances.stream()
                    .sorted(Comparator.comparing(Instance::getIp, Comparator.nullsLast(String::compareTo))
                            .thenComparingInt(Instance::getPort))
                    .toList();
            int total = sortedInstances.size();
            int fromIndex = Math.min((normalizedPageNo - 1) * normalizedPageSize, total);
            int toIndex = Math.min(fromIndex + normalizedPageSize, total);
            List<Map<String, Object>> page = sortedInstances.subList(fromIndex, toIndex).stream()
                    .map(this::probeInstanceAsync)
                    .map(CompletableFuture::join)
                    .toList();
            result.put("available", true);
            result.put("message", null);
            result.put("serviceName", resolvedServiceName);
            result.put("groupName", normalizedGroup);
            result.put("total", total);
            result.put("instances", page);
        } catch (Exception exception) {
            result.put("available", false);
            result.put("message", "Nacos 服务实例暂不可用，请检查注册中心连接");
            result.put("serviceName", normalizedServiceName);
            result.put("groupName", blank(groupName) ? defaultGroup(discoveryProperties()) : groupName.trim());
            result.put("total", 0);
            result.put("instances", List.of());
        }
        return result;
    }

    private CompletableFuture<Map<String, Object>> probeInstanceAsync(Instance instance) {
        return CompletableFuture.supplyAsync(() -> instanceDetail(instance), actuatorExecutor)
                .exceptionally(error -> instanceDetailFailure(instance));
    }

    private Map<String, Object> instanceDetailFailure(Instance instance) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("instanceId", instance.getInstanceId());
        result.put("ip", instance.getIp());
        result.put("port", instance.getPort());
        result.put("weight", instance.getWeight());
        result.put("healthy", instance.isHealthy());
        result.put("enabled", instance.isEnabled());
        result.put("ephemeral", instance.isEphemeral());
        result.put("clusterName", instance.getClusterName());
        result.put("serviceName", instance.getServiceName());
        result.put("metadata", safeMetadata(instance.getMetadata()));
        Map<String, Object> actuator = new LinkedHashMap<>();
        actuator.put("status", "UNREACHABLE");
        actuator.put("message", "Actuator 探测失败");
        result.put("actuator", actuator);
        return result;
    }

    private Map<String, Object> serviceSummary(NacosConsoleClient.ServiceRef serviceRef) {
        List<Instance> instances;
        try {
            instances = namingService().getAllInstances(serviceRef.serviceName(), serviceRef.groupName());
        } catch (Exception exception) {
            log.debug("读取服务实例失败，service={}, message={}", serviceRef.serviceName(), exception.getMessage());
            instances = List.of();
        }
        int instanceCount = instances == null ? 0 : instances.size();
        int healthyCount = instances == null ? 0 : (int) instances.stream()
                .filter(instance -> instance.isHealthy() && instance.isEnabled())
                .count();
        int enabledCount = instances == null ? 0 : (int) instances.stream()
                .filter(Instance::isEnabled)
                .count();
        long clusterCount = instances == null ? 0 : instances.stream()
                .map(Instance::getClusterName)
                .filter(value -> value != null && !value.isBlank())
                .distinct()
                .count();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("serviceName", serviceRef.serviceName());
        result.put("groupName", serviceRef.groupName());
        result.put("instanceCount", instanceCount);
        result.put("enabledInstanceCount", enabledCount);
        result.put("healthyInstanceCount", healthyCount);
        result.put("clusterCount", clusterCount);
        result.put("status", serviceStatus(instanceCount, enabledCount, healthyCount));
        return result;
    }

    private Map<String, Object> instanceDetail(Instance instance) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("instanceId", instance.getInstanceId());
        result.put("ip", instance.getIp());
        result.put("port", instance.getPort());
        result.put("weight", instance.getWeight());
        result.put("healthy", instance.isHealthy());
        result.put("enabled", instance.isEnabled());
        result.put("ephemeral", instance.isEphemeral());
        result.put("clusterName", instance.getClusterName());
        result.put("serviceName", instance.getServiceName());

        Map<String, String> metadata = safeMetadata(instance.getMetadata());
        result.put("metadata", metadata);
        result.put("actuator", probeActuator(instance));
        return result;
    }

    private Map<String, String> safeMetadata(Map<String, String> metadata) {
        if (metadata == null || metadata.isEmpty()) return Map.of();
        Map<String, String> safe = new LinkedHashMap<>();
        for (String key : METADATA_ALLOW_LIST) {
            String value = metadata.get(key);
            if (value != null && !value.isBlank()) safe.put(key, value);
        }
        return safe;
    }

    private Map<String, Object> probeActuator(Instance instance) {
        Map<String, Object> result = new LinkedHashMap<>();
        URI uri;
        try {
            uri = managementUri(instance);
        } catch (RuntimeException exception) {
            result.put("status", "NOT_CONFIGURED");
            result.put("message", "实例未注册有效的管理地址");
            return result;
        }
        if (uri == null) {
            result.put("status", "NOT_CONFIGURED");
            result.put("message", "实例未注册管理端口");
            return result;
        }

        try {
            HttpRequest request = HttpRequest.newBuilder(uri)
                    .timeout(ACTUATOR_TIMEOUT)
                    .GET()
                    .build();
            HttpResponse<Void> response = httpClient.send(request, HttpResponse.BodyHandlers.discarding());
            int statusCode = response.statusCode();
            result.put("httpStatus", statusCode);
            if (statusCode >= 200 && statusCode < 300) {
                result.put("status", "UP");
                result.put("message", "Actuator 可访问");
            } else if (statusCode == 404) {
                // 服务未暴露 Actuator 端点（或注册的上下文路径不匹配）。这属于部署配置差异，
                // 不能等同于服务不健康，否则监控页会全量飘红。
                result.put("status", "NOT_EXPOSED");
                result.put("message", "未开放 Actuator 健康端点");
            } else {
                result.put("status", "DOWN");
                result.put("message", "Actuator 返回异常状态");
            }
        } catch (IOException exception) {
            result.put("status", "UNREACHABLE");
            result.put("message", "Actuator 不可达");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            result.put("status", "UNREACHABLE");
            result.put("message", "Actuator 探测被中断");
        }
        return result;
    }

    /**
     * 业务实例地址和端口是管理端点的默认目标，注册元数据只负责覆盖特殊部署场景。
     */
    private URI managementUri(Instance instance) {
        Map<String, String> metadata = safeMetadata(instance.getMetadata());
        String address = value(metadata.get("management.address"));
        Integer port = parsePort(metadata.get("management.port"));
        String scheme = value(metadata.get("management.scheme"));

        if (address != null && address.contains("://")) {
            URI addressUri = URI.create(address);
            if (addressUri.getHost() == null) throw new IllegalArgumentException("管理地址无效");
            if (scheme == null) scheme = addressUri.getScheme();
            if (port == null && addressUri.getPort() > 0) port = addressUri.getPort();
            if ((addressUri.getPath() != null && !addressUri.getPath().isBlank()
                    && !"/".equals(addressUri.getPath()))
                    || addressUri.getQuery() != null || addressUri.getFragment() != null) {
                throw new IllegalArgumentException("管理地址不应包含路径或查询参数");
            }
            address = addressUri.getHost();
        } else {
            address = address == null ? value(instance.getIp()) : address.trim();
            if (address == null) return null;
            if (address.startsWith("[") && address.endsWith("]")) {
                address = address.substring(1, address.length() - 1);
            }
            if (address.contains("/") || address.contains("?") || address.contains("#")) {
                throw new IllegalArgumentException("管理地址无效");
            }
        }
        if (port == null) port = parsePort(instance.getPort());
        if (port == null) return null;
        if (scheme == null) scheme = "http";
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            throw new IllegalArgumentException("管理地址协议不受支持");
        }

        String contextPath = value(metadata.get("management.context-path"));
        if (contextPath == null) contextPath = value(metadata.get("server.servlet.context-path"));
        if (contextPath == null) contextPath = monitorProperties.contextPathFor(instance.getServiceName());
        if (contextPath == null || "/".equals(contextPath)) contextPath = "";
        if (!contextPath.isBlank() && !contextPath.startsWith("/")) contextPath = "/" + contextPath;
        if (contextPath.length() > 1) contextPath = contextPath.replaceAll("/+$", "");
        if (contextPath.contains("..") || contextPath.contains("?") || contextPath.contains("#")) {
            throw new IllegalArgumentException("管理上下文路径无效");
        }
        return URI.create(scheme.toLowerCase() + "://" + formatHost(address) + ":" + port
                + contextPath + "/actuator/health");
    }

    private String formatHost(String address) {
        return address.contains(":") && !address.startsWith("[") ? "[" + address + "]" : address;
    }

    /**
     * 服务列表优先走 Nacos 控制台 v3 接口；控制台不可用时退回客户端 SDK。
     */
    private NacosConsoleClient.ServicePage listServices(int pageNo, int pageSize) {
        try {
            return nacosConsoleClient.listServices(pageNo, pageSize);
        } catch (Exception consoleFailure) {
            log.warn("Nacos 控制台服务列表查询失败，退回客户端 SDK：{}", consoleFailure.getMessage());
        }
        NamingService namingService = namingService();
        NacosDiscoveryProperties properties = discoveryProperties();
        String namespace = value(properties == null ? null : properties.getNamespace());
        String defaultGroup = defaultGroup(properties);
        try {
            ListView<String> servicePage = namingService.getServicesOfServer(pageNo, pageSize, namespace);
            List<NacosConsoleClient.ServiceRef> serviceRefs = new ArrayList<>();
            List<String> data = servicePage.getData() == null ? List.<String>of() : servicePage.getData();
            for (String serviceKey : data) {
                ServiceKey parsed = parseServiceKey(serviceKey, defaultGroup);
                serviceRefs.add(new NacosConsoleClient.ServiceRef(parsed.serviceName(), parsed.groupName()));
            }
            return new NacosConsoleClient.ServicePage(servicePage.getCount(), serviceRefs, null);
        } catch (Exception sdkFailure) {
            throw new IllegalStateException("查询 Nacos 服务列表失败: " + sdkFailure.getMessage(), sdkFailure);
        }
    }
    private NamingService namingService() {
        NacosServiceManager manager = serviceManagerProvider.getIfAvailable();
        if (manager == null) throw new IllegalStateException("Nacos 服务发现未启用");
        NamingService namingService = manager.getNamingService();
        if (namingService == null) throw new IllegalStateException("Nacos 服务发现未初始化");
        return namingService;
    }

    private NacosDiscoveryProperties discoveryProperties() {
        return discoveryPropertiesProvider.getIfAvailable();
    }

    private String defaultGroup(NacosDiscoveryProperties properties) {
        String group = value(properties == null ? null : properties.getGroup());
        return group == null ? "DEFAULT_GROUP" : group;
    }

    private ServiceKey parseServiceKey(String serviceKey, String defaultGroup) {
        if (serviceKey == null || serviceKey.isBlank()) {
            return new ServiceKey("未知服务", defaultGroup);
        }
        int separator = serviceKey.indexOf("@@");
        if (separator > 0 && separator < serviceKey.length() - 2) {
            return new ServiceKey(serviceKey.substring(separator + 2), serviceKey.substring(0, separator));
        }
        return new ServiceKey(serviceKey, defaultGroup);
    }

    private Map<String, Object> page(int pageNo, int pageSize) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    private int normalizePageSize(int pageSize) {
        return pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
    }

    private Integer parsePort(String value) {
        try {
            int port = Integer.parseInt(value == null ? "" : value.trim());
            return port >= 1 && port <= 65535 ? port : null;
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Integer parsePort(int value) {
        return value >= 1 && value <= 65535 ? value : null;
    }

    private String serviceStatus(int instanceCount, int enabledCount, int healthyCount) {
        if (instanceCount == 0) return "EMPTY";
        if (enabledCount == 0) return "DOWN";
        if (healthyCount == enabledCount) return "UP";
        if (healthyCount > 0) return "DEGRADED";
        return "DOWN";
    }

    private String value(String value) {
        return blank(value) ? null : value.trim();
    }

    private boolean blank(String value) {
        return value == null || value.isBlank();
    }

    @PreDestroy
    public void shutdownActuatorExecutor() {
        actuatorExecutor.shutdownNow();
    }

    private record ServiceKey(String serviceName, String groupName) {
    }
}
