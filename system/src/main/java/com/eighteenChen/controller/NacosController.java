package com.eighteenChen.controller;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.eighteenChen.framework.common.response.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Tag(name = "Nacos监控")
@RestController
@RequestMapping("/monitor/nacos")
public class NacosController {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 200;
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final List<String> CONFIG_COLUMNS = List.of(
            "id", "dataId", "groupName", "namespaceId", "appName", "type", "md5");

    private final HttpClient httpClient;
    private final String consoleBaseUrl;
    private final String username;
    private final String password;
    private final String namespaceId;
    private final String defaultGroup;

    private volatile String accessToken;
    private volatile Instant accessTokenExpiresAt = Instant.EPOCH;

    @Autowired
    public NacosController(
            @Value("${miosen.nacos-monitor.console-addr:}") String consoleAddr,
            @Value("${miosen.nacos-monitor.username:${spring.nacos.username:${CORE_NACOS_USERNAME:}}}") String username,
            @Value("${miosen.nacos-monitor.password:${spring.nacos.password:${CORE_NACOS_PASSWORD:}}}") String password,
            @Value("${miosen.nacos-monitor.namespace:}") String namespaceId,
            @Value("${miosen.nacos-monitor.group:DEFAULT_GROUP}") String defaultGroup) {
        this(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(),
                consoleAddr, username, password, namespaceId, defaultGroup);
    }

    NacosController(HttpClient httpClient, String consoleAddr, String username, String password,
                    String namespaceId, String defaultGroup) {
        this.httpClient = httpClient;
        this.consoleBaseUrl = normalizeConsoleBaseUrl(consoleAddr);
        this.username = valueOrEmpty(username);
        this.password = valueOrEmpty(password);
        this.namespaceId = valueOrEmpty(namespaceId);
        this.defaultGroup = isBlank(defaultGroup) ? "DEFAULT_GROUP" : defaultGroup.trim();
    }

    @Operation(summary = "获取Nacos服务列表")
    @GetMapping("/services")
    public Result<Object> getServices(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        Map<String, Object> params = pageParams(pageNo, pageSize);
        addNamespace(params);
        return fetch("/v3/console/ns/service/list", params, "获取Nacos服务列表失败");
    }

    @Operation(summary = "获取Nacos服务详情")
    @GetMapping("/service/detail")
    public Result<Object> getServiceDetail(
            @RequestParam String serviceName,
            @RequestParam(required = false) String groupName) {
        Map<String, Object> params = serviceParams(serviceName, groupName);
        return fetch("/v3/console/ns/service", params, "获取Nacos服务详情失败");
    }

    @Operation(summary = "获取Nacos服务实例列表")
    @GetMapping("/service/instances")
    public Result<Object> getServiceInstances(
            @RequestParam String serviceName,
            @RequestParam(required = false) String groupName,
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "100") int pageSize) {
        Map<String, Object> params = serviceParams(serviceName, groupName);
        params.putAll(pageParams(pageNo, pageSize));
        return fetch("/v3/console/ns/instance/list", params, "获取Nacos服务实例列表失败");
    }

    @Operation(summary = "获取Nacos配置列表")
    @GetMapping("/configs")
    public Result<Object> getConfigs(
            @RequestParam(defaultValue = "1") int pageNo,
            @RequestParam(defaultValue = "20") int pageSize) {
        if (consoleBaseUrl.isEmpty()) return notConfigured();
        Map<String, Object> params = pageParams(pageNo, pageSize);
        addNamespace(params);
        try {
            JSONObject page = (JSONObject) requestConsole("/v3/console/cs/config/list", params);
            // 远程配置可能含数据库密码、JWT 和通知密钥，只返回列表元数据。
            JSONArray metadata = new JSONArray();
            JSONArray items = page.getJSONArray("pageItems");
            if (items != null) {
                for (int i = 0; i < items.size(); i++) {
                    JSONObject entry = items.getJSONObject(i);
                    JSONObject row = new JSONObject();
                    for (String key : CONFIG_COLUMNS) {
                        if (entry.containsKey(key)) {
                            row.put(key, entry.get(key));
                        }
                    }
                    metadata.add(row);
                }
            }
            return Result.success(Map.of("pageItems", metadata, "totalCount", page.getIntValue("totalCount"),
                    "pageNumber", page.getIntValue("pageNumber"), "pagesAvailable", page.getIntValue("pagesAvailable")));
        } catch (Exception exception) {
            return Result.error("获取Nacos配置列表失败: " + exception.getMessage());
        }
    }

    @Operation(summary = "获取Nacos集群节点")
    @GetMapping("/cluster")
    public Result<Object> getClusterStatus() {
        return fetch("/v3/console/core/cluster/nodes", Map.of(), "获取Nacos集群状态失败");
    }

    private Result<Object> fetch(String path, Map<String, Object> params, String errorPrefix) {
        if (consoleBaseUrl.isEmpty()) return notConfigured();
        try {
            return Result.success(requestConsole(path, params));
        } catch (Exception exception) {
            return Result.error(errorPrefix + ": " + exception.getMessage());
        }
    }

    private static Result<Object> notConfigured() {
        return Result.error("未配置 Nacos 监控");
    }

    private Object requestConsole(String path, Map<String, Object> params) throws Exception {
        Map<String, Object> requestParams = new LinkedHashMap<>(params);
        String token = getAccessToken();
        if (!isBlank(token)) {
            requestParams.put("accessToken", token);
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(buildUri(path, requestParams))
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return unwrapResponse(response);
    }

    private Object unwrapResponse(HttpResponse<String> response) throws IOException {
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Nacos控制台返回HTTP " + response.statusCode());
        }

        JSONObject envelope;
        try {
            envelope = JSON.parseObject(response.body());
        } catch (RuntimeException exception) {
            throw new IOException("Nacos控制台返回了无法解析的数据", exception);
        }

        Integer code = envelope.getInteger("code");
        if (code == null || code != 0) {
            String message = envelope.getString("message");
            throw new IOException(isBlank(message) ? "Nacos控制台返回失败" : message);
        }
        return envelope.get("data");
    }

    private String getAccessToken() throws Exception {
        if (isBlank(username)) {
            return null;
        }
        if (!isBlank(accessToken) && Instant.now().isBefore(accessTokenExpiresAt)) {
            return accessToken;
        }

        synchronized (this) {
            if (!isBlank(accessToken) && Instant.now().isBefore(accessTokenExpiresAt)) {
                return accessToken;
            }

            String form = "username=" + encode(username) + "&password=" + encode(password);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(buildUri("/v3/auth/user/login", Map.of()))
                    .timeout(REQUEST_TIMEOUT)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new IOException("Nacos登录返回HTTP " + response.statusCode());
            }

            JSONObject envelope = JSON.parseObject(response.body());
            JSONObject tokenData = envelope.getJSONObject("data");
            if (tokenData == null) {
                tokenData = envelope;
            }
            String token = tokenData.getString("accessToken");
            if (isBlank(token)) {
                throw new IOException("Nacos登录响应缺少accessToken");
            }

            long ttlSeconds = tokenData.getLongValue("tokenTtl", 18000L);
            accessToken = token;
            accessTokenExpiresAt = Instant.now().plusSeconds(Math.max(30L, ttlSeconds - 60L));
            return accessToken;
        }
    }

    private Map<String, Object> pageParams(int pageNo, int pageSize) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("pageNo", Math.max(1, pageNo));
        int normalizedPageSize = pageSize <= 0 ? DEFAULT_PAGE_SIZE : Math.min(pageSize, MAX_PAGE_SIZE);
        params.put("pageSize", normalizedPageSize);
        return params;
    }

    private Map<String, Object> serviceParams(String serviceName, String groupName) {
        if (isBlank(serviceName)) {
            throw new IllegalArgumentException("serviceName不能为空");
        }
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("serviceName", serviceName.trim());
        params.put("groupName", isBlank(groupName) ? defaultGroup : groupName.trim());
        addNamespace(params);
        return params;
    }

    private void addNamespace(Map<String, Object> params) {
        if (!isBlank(namespaceId)) {
            params.put("namespaceId", namespaceId);
        }
    }

    private URI buildUri(String path, Map<String, Object> params) {
        StringBuilder url = new StringBuilder(consoleBaseUrl).append(path);
        boolean first = true;
        for (Map.Entry<String, Object> entry : params.entrySet()) {
            if (entry.getValue() == null || isBlank(String.valueOf(entry.getValue()))) {
                continue;
            }
            url.append(first ? '?' : '&');
            first = false;
            url.append(encode(entry.getKey())).append('=').append(encode(String.valueOf(entry.getValue())));
        }
        return URI.create(url.toString());
    }

    private static String normalizeConsoleBaseUrl(String consoleAddr) {
        String normalized = valueOrEmpty(consoleAddr);
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String valueOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
