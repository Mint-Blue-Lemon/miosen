package com.eighteenChen.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Nacos 控制台 v3 接口客户端。
 *
 * <p>Nacos 3 服务端已下线 v1 客户端接口，Nacos 客户端 SDK 的
 * {@code NamingService#getServicesOfServer} 在 v3 上会返回空列表（不报错），
 * 因此服务列表统一走控制台 v3 接口，实例查询继续使用可用的 SDK 能力。</p>
 */
@Slf4j
@Component
public class NacosConsoleClient {

    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final int MAX_PAGE_SIZE = 200;
    private static final long SERVICE_CACHE_MILLIS = 5000L;

    private final HttpClient httpClient;
    private final String consoleBaseUrl;
    private final String username;
    private final String password;
    private final String namespaceId;
    private final String defaultGroup;

    private volatile String accessToken;
    private volatile Instant accessTokenExpiresAt = Instant.EPOCH;
    private volatile List<ServiceRef> cachedServices = List.of();
    private volatile long cachedServicesAt;

    public NacosConsoleClient(
            @Value("${miosen.nacos-monitor.console-addr:http://127.0.0.1:8080}") String consoleAddr,
            @Value("${spring.nacos.username:}") String username,
            @Value("${spring.nacos.password:}") String password,
            @Value("${miosen.nacos-monitor.namespace:}") String namespaceId,
            @Value("${miosen.nacos-monitor.group:DEFAULT_GROUP}") String defaultGroup) {
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        this.consoleBaseUrl = normalizeConsoleBaseUrl(consoleAddr);
        this.username = valueOrEmpty(username);
        this.password = valueOrEmpty(password);
        this.namespaceId = valueOrEmpty(namespaceId);
        this.defaultGroup = isBlank(defaultGroup) ? "DEFAULT_GROUP" : defaultGroup.trim();
    }

    public String defaultGroup() {
        return defaultGroup;
    }

    /**
     * 分页读取服务列表。
     */
    public ServicePage listServices(int pageNo, int pageSize) throws IOException {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("pageNo", Math.max(1, pageNo));
        params.put("pageSize", pageSize <= 0 ? 20 : Math.min(pageSize, MAX_PAGE_SIZE));
        addNamespace(params);

        JSONObject data = requestJsonObject("/v3/console/ns/service/list", params);
        int total = data.getIntValue("totalCount", 0);
        List<ServiceRef> services = new ArrayList<>();
        JSONArray items = data.getJSONArray("pageItems");
        if (items != null) {
            for (int index = 0; index < items.size(); index++) {
                JSONObject item = items.getJSONObject(index);
                if (item == null) {
                    continue;
                }
                String name = item.getString("name");
                if (isBlank(name)) {
                    continue;
                }
                String group = item.getString("groupName");
                services.add(new ServiceRef(name.trim(), isBlank(group) ? defaultGroup : group.trim()));
            }
        }
        return new ServicePage(total, services, null);
    }

    /**
     * 按注册名（忽略大小写）解析真实服务名。
     *
     * <p>历史服务的 spring.application.name 存在大小写不一致（如 Gateway / Messaging），
     * 直接按名称查询实例会查不到，这里统一按真实注册名纠正。</p>
     */
    public String resolveServiceName(String requested) {
        if (isBlank(requested)) {
            return requested;
        }
        String trimmed = requested.trim();
        for (ServiceRef ref : cachedServices()) {
            if (ref.serviceName().equalsIgnoreCase(trimmed)) {
                return ref.serviceName();
            }
        }
        return trimmed;
    }

    private List<ServiceRef> cachedServices() {
        long now = System.currentTimeMillis();
        List<ServiceRef> cached = cachedServices;
        if (!cached.isEmpty() && now - cachedServicesAt < SERVICE_CACHE_MILLIS) {
            return cached;
        }
        try {
            List<ServiceRef> services = listServices(1, MAX_PAGE_SIZE).services();
            cachedServices = services;
            cachedServicesAt = now;
            return services;
        } catch (IOException exception) {
            log.debug("读取 Nacos 服务列表失败，沿用缓存：{}", exception.getMessage());
            return cached;
        }
    }

    private JSONObject requestJsonObject(String path, Map<String, Object> params) throws IOException {
        Map<String, Object> requestParams = new LinkedHashMap<>(params);
        try {
            String token = getAccessToken();
            if (!isBlank(token)) {
                requestParams.put("accessToken", token);
            }
        } catch (IOException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IOException("Nacos 控制台登录失败: " + exception.getMessage(), exception);
        }

        HttpRequest request = HttpRequest.newBuilder()
                .uri(buildUri(path, requestParams))
                .timeout(REQUEST_TIMEOUT)
                .GET()
                .build();
        HttpResponse<String> response;
        try {
            response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IOException("Nacos 控制台请求被中断", exception);
        }
        return unwrapResponse(response);
    }

    private JSONObject unwrapResponse(HttpResponse<String> response) throws IOException {
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new IOException("Nacos控制台返回HTTP " + response.statusCode());
        }
        JSONObject envelope;
        try {
            envelope = JSON.parseObject(response.body());
        } catch (RuntimeException exception) {
            throw new IOException("Nacos控制台返回了无法解析的数据", exception);
        }
        if (envelope == null) {
            throw new IOException("Nacos控制台返回空响应");
        }
        Integer code = envelope.getInteger("code");
        if (code == null || code != 0) {
            String message = envelope.getString("message");
            throw new IOException(isBlank(message) ? "Nacos控制台返回失败" : message);
        }
        JSONObject data = envelope.getJSONObject("data");
        return data == null ? new JSONObject() : data;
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
            JSONObject tokenData = envelope == null ? null : envelope.getJSONObject("data");
            if (tokenData == null) {
                tokenData = envelope;
            }
            String token = tokenData == null ? null : tokenData.getString("accessToken");
            if (isBlank(token)) {
                throw new IOException("Nacos登录响应缺少accessToken");
            }
            long ttlSeconds = tokenData.getLongValue("tokenTtl", 18000L);
            accessToken = token;
            accessTokenExpiresAt = Instant.now().plusSeconds(Math.max(30L, ttlSeconds - 60L));
            return accessToken;
        }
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
        String normalized = isBlank(consoleAddr) ? "http://127.0.0.1:8080" : consoleAddr.trim();
        while (normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized.endsWith("/nacos") ? normalized : normalized + "/nacos";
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

    /** 服务注册信息。 */
    public record ServiceRef(String serviceName, String groupName) {
    }

    /** 服务列表分页结果。 */
    public record ServicePage(int total, List<ServiceRef> services, String message) {
    }
}