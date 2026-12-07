package com.eighteenChen.gateway.config;

import com.eighteenChen.framework.security.api.ApiAccessPolicyCache;
import com.eighteenChen.framework.security.api.ApiVersionProperties;
import com.eighteenChen.framework.security.api.ApiVersions;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.route.Route;
import org.springframework.cloud.gateway.support.ServerWebExchangeUtils;
import org.springframework.data.redis.core.ReactiveHashOperations;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.net.URI;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 网关接口访问策略解析器。
 *
 * <p>策略唯一来源是 system 的接口管理数据同步到 Redis 的共享索引。
 * 网关不连接业务数据库，也不维护 URL 白名单。</p>
 *
 * <p>为避免每个请求都依赖一次 Redis 往返（Redis 抖动会导致登录等接口偶发 503），
 * 网关在内存中维护一份全量策略快照并定期刷新；只有快照尚未就绪时才回退到实时读取。</p>
 */
@Component
@Slf4j
public class GatewayApiPermissionResolver {

    /** 路由元数据：外部请求路径前缀。 */
    static final String EXTERNAL_PATH_PREFIX_METADATA = "miosen.gateway.external-path-prefix";
    /** 路由元数据：下游服务请求路径前缀。 */
    static final String DOWNSTREAM_PATH_PREFIX_METADATA = "miosen.gateway.downstream-path-prefix";
    /** 路由元数据：接口策略所属服务名。 */
    static final String SERVICE_NAME_METADATA = "miosen.gateway.service-name";

    private static final Duration SNAPSHOT_READ_TIMEOUT = Duration.ofSeconds(10);

    private final ReactiveStringRedisTemplate redisTemplate;
    private final Duration lookupTimeout;

    @org.springframework.beans.factory.annotation.Autowired
    private ApiVersionProperties apiVersions = new ApiVersionProperties();

    /** serviceName -> (METHOD:path -> policy)。 */
    private final Map<String, Map<String, Integer>> policySnapshot = new ConcurrentHashMap<>();
    private volatile boolean snapshotLoaded = false;
    private Disposable refreshSubscription;

    @Value("${miosen.security.api-policy.refresh-interval:15s}")
    private String refreshInterval = "15s";

    public GatewayApiPermissionResolver(
            ReactiveStringRedisTemplate redisTemplate,
            @Value("${miosen.security.api-policy.lookup-timeout:5s}") String lookupTimeout) {
        this.redisTemplate = redisTemplate;
        this.lookupTimeout = parseDuration(lookupTimeout);
    }

    @PostConstruct
    void startPolicySnapshotRefresh() {
        Duration interval = parseDuration(refreshInterval);
        refreshSubscription = Flux.interval(Duration.ZERO, interval)
                .onBackpressureDrop()
                .concatMap(tick -> refreshPolicySnapshot()
                        .onErrorResume(error -> {
                            log.warn("刷新接口访问策略快照失败，继续使用上一版本: {}", error.getMessage());
                            return Mono.empty();
                        }))
                .subscribeOn(Schedulers.boundedElastic())
                .subscribe();
        log.info("接口访问策略快照刷新已启动，间隔={}", interval);
    }

    @PreDestroy
    void stopPolicySnapshotRefresh() {
        if (refreshSubscription != null) {
            refreshSubscription.dispose();
        }
    }

    /**
     * 全量加载各服务的策略 Hash。只有所有 key 都读取成功时才替换内存快照，
     * 避免 Redis 抖动导致部分服务策略丢失。
     */
    Mono<Void> refreshPolicySnapshot() {
        return redisTemplate.keys(ApiAccessPolicyCache.KEY_PREFIX + "*")
                .collectList()
                .flatMap(keys -> {
                    if (keys == null || keys.isEmpty()) {
                        return Mono.just(Map.<String, Map<String, Integer>>of());
                    }
                    ReactiveHashOperations<String, String, String> hashOperations = redisTemplate.opsForHash();
                    return Flux.fromIterable(keys)
                            .flatMap(key -> hashOperations.entries(key)
                                    .collectMap(entry -> entry.getKey(), entry -> entry.getValue())
                                    .map(entries -> {
                                        Map<String, Integer> policies = toPolicyMap(entries);
                                        return new java.util.AbstractMap.SimpleImmutableEntry<>(key, policies);
                                    }))
                            .collectMap(entry -> entry.getKey(), entry -> entry.getValue());
                })
                .timeout(SNAPSHOT_READ_TIMEOUT)
                .doOnNext(loaded -> {
                    Map<String, Map<String, Integer>> next = new HashMap<>();
                    loaded.forEach((key, policies) -> {
                        String serviceName = ApiAccessPolicyCache.normalizeServiceName(
                                key.substring(ApiAccessPolicyCache.KEY_PREFIX.length()));
                        next.put(serviceName, policies);
                    });
                    policySnapshot.clear();
                    policySnapshot.putAll(next);
                    if (!snapshotLoaded) {
                        snapshotLoaded = true;
                        log.info("接口访问策略快照加载完成，服务数={}, 策略字段={}",
                                next.size(), next.values().stream().mapToInt(Map::size).sum());
                    }
                })
                .then();
    }

    private Map<String, Integer> toPolicyMap(Map<String, String> entries) {
        Map<String, Integer> policies = new HashMap<>(entries.size());
        entries.forEach((field, value) -> {
            try {
                policies.put(field, ApiAccessPolicyCache.parsePolicy(value));
            } catch (RuntimeException error) {
                log.warn("忽略无效的接口策略: field={}, value={}", field, value);
            }
        });
        return policies;
    }

    public Mono<Integer> resolve(ServerWebExchange exchange) {
        String serviceName = resolveServiceName(exchange);
        String downstreamPath = resolveDownstreamPath(exchange);
        if (serviceName == null || serviceName.isBlank()) {
            return Mono.error(new ApiPolicyUnavailableException("无法识别接口所属服务"));
        }

        String version = ApiVersions.resolve(exchange.getRequest().getHeaders().get(apiVersions.getHeader()),
                apiVersions.getDefaultVersion());
        List<String> fields = ApiAccessPolicyCache.lookupFields(
                exchange.getRequest().getMethod().name(), downstreamPath, version);
        Map<String, Integer> policies = policySnapshot.get(
                ApiAccessPolicyCache.normalizeServiceName(serviceName));
        if (policies != null) {
            return Mono.just(firstPolicy(policies, fields));
        }
        if (snapshotLoaded) {
            // 快照已加载但没有该服务的策略：按未登记处理，避免每个请求都回源 Redis。
            log.debug("接口访问策略快照中不存在服务: {}", serviceName);
            return Mono.just(ApiAccessPolicyCache.POLICY_DISABLED);
        }

        ReactiveHashOperations<String, String, String> hashOperations = redisTemplate.opsForHash();
        return hashOperations.multiGet(ApiAccessPolicyCache.indexKey(serviceName), fields)
                .map(values -> firstPolicy(values, serviceName, downstreamPath))
                .defaultIfEmpty(ApiAccessPolicyCache.POLICY_DISABLED)
                .timeout(lookupTimeout)
                .onErrorMap(error -> error instanceof ApiPolicyUnavailableException
                        ? error
                        : new ApiPolicyUnavailableException("共享接口策略读取失败"))
                .doOnError(error -> log.warn("读取接口访问策略失败: service={}, path={}, message={}",
                        serviceName, downstreamPath, error.getMessage()));
    }

    private int firstPolicy(Map<String, Integer> policies, List<String> fields) {
        for (String field : fields) {
            Integer policy = policies.get(field);
            if (policy != null) {
                return policy;
            }
        }
        return ApiAccessPolicyCache.POLICY_DISABLED;
    }

    private int firstPolicy(List<String> values, String serviceName, String path) {
        if (values != null) {
            for (String value : values) {
                if (value != null) {
                    return ApiAccessPolicyCache.parsePolicy(value);
                }
            }
        }
        log.debug("接口访问策略未命中: service={}, path={}", serviceName, path);
        return ApiAccessPolicyCache.POLICY_DISABLED;
    }

    private Duration parseDuration(String value) {
        if (value == null || value.isBlank()) {
            return Duration.ofSeconds(2);
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        try {
            if (normalized.startsWith("p")) {
                return Duration.parse(value.trim());
            }

            String number = normalized;
            String unit = "ms";
            if (normalized.endsWith("ms")) {
                number = normalized.substring(0, normalized.length() - 2);
            } else if (normalized.endsWith("s")) {
                number = normalized.substring(0, normalized.length() - 1);
                unit = "s";
            } else if (normalized.endsWith("m")) {
                number = normalized.substring(0, normalized.length() - 1);
                unit = "m";
            } else if (normalized.endsWith("h")) {
                number = normalized.substring(0, normalized.length() - 1);
                unit = "h";
            }

            long amount = Long.parseLong(number.trim());
            if (amount <= 0) {
                throw new IllegalArgumentException("接口策略查询超时时间必须大于 0");
            }
            return switch (unit) {
                case "s" -> Duration.ofSeconds(amount);
                case "m" -> Duration.ofMinutes(amount);
                case "h" -> Duration.ofHours(amount);
                default -> Duration.ofMillis(amount);
            };
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("接口策略查询超时时间格式无效: " + value, e);
        }
    }

    String resolveServiceName(ServerWebExchange exchange) {
        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        if (route != null) {
            String configuredServiceName = metadataValue(route, SERVICE_NAME_METADATA);
            if (configuredServiceName != null) {
                return configuredServiceName;
            }
            URI uri = route.getUri();
            if (uri != null && "lb".equalsIgnoreCase(uri.getScheme()) && uri.getHost() != null) {
                return uri.getHost();
            }
            if (route.getId() != null && !route.getId().isBlank()) {
                return route.getId();
            }
        }

        // 未匹配到路由时不再根据 URL 前缀猜测服务，避免动态路由误读其他服务的策略。
        return null;
    }

    static String resolveDownstreamPath(ServerWebExchange exchange) {
        Route route = exchange.getAttribute(ServerWebExchangeUtils.GATEWAY_ROUTE_ATTR);
        Map<String, Object> metadata = route == null ? Map.of() : route.getMetadata();
        return resolveDownstreamPath(exchange.getRequest().getURI().getRawPath(), metadata);
    }

    static String resolveDownstreamPath(String rawPath, Map<String, Object> metadata) {
        if (rawPath == null || rawPath.isBlank() || metadata == null || metadata.isEmpty()) {
            return rawPath;
        }
        String externalPrefix = normalizePrefix(metadata.get(EXTERNAL_PATH_PREFIX_METADATA));
        String downstreamPrefix = normalizePrefix(metadata.get(DOWNSTREAM_PATH_PREFIX_METADATA));
        if (externalPrefix == null || downstreamPrefix == null) {
            return rawPath;
        }
        if (rawPath.equals(externalPrefix)) {
            return downstreamPrefix;
        }
        if (!rawPath.startsWith(externalPrefix + "/")) {
            return rawPath;
        }
        String suffix = rawPath.substring(externalPrefix.length());
        if ("/".equals(downstreamPrefix)) {
            return suffix.isEmpty() ? "/" : suffix;
        }
        return downstreamPrefix + suffix;
    }

    private static String metadataValue(Route route, String key) {
        if (route == null || route.getMetadata() == null) {
            return null;
        }
        Object value = route.getMetadata().get(key);
        if (value == null) {
            return null;
        }
        String text = value.toString().trim();
        return text.isEmpty() ? null : text;
    }

    private static String normalizePrefix(Object value) {
        if (value == null) {
            return null;
        }
        String prefix = value.toString().trim();
        if (prefix.isEmpty()) {
            return null;
        }
        if (!prefix.startsWith("/")) {
            prefix = "/" + prefix;
        }
        while (prefix.contains("//")) {
            prefix = prefix.replace("//", "/");
        }
        if (prefix.length() > 1 && prefix.endsWith("/")) {
            prefix = prefix.substring(0, prefix.length() - 1);
        }
        return prefix;
    }

    static final class ApiPolicyUnavailableException extends RuntimeException {

        ApiPolicyUnavailableException(String message) {
            super(message);
        }
    }
}
