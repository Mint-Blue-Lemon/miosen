package com.eighteenChen.framework.web.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.ManagementEntity.Api;
import com.eighteenChen.ManagementEntity.ApiSyncState;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.security.api.ApiAccessPolicyCache;
import com.eighteenChen.framework.web.config.CoreApiNamespace;
import com.eighteenChen.mapper.ApiMapper;
import com.eighteenChen.mapper.ApiSyncStateMapper;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Slf4j
@Service
public class ApiSyncService extends ServiceImpl<ApiMapper, Api> {

    private static final String DEFAULT_API_VERSION = "default";

    @Resource(name = "requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Resource
    private RedissonClient redissonClient;

    @Resource
    private ApiSyncStateMapper apiSyncStateMapper;

    @Resource
    private RedisUtils redisUtils;

    @Value("${server.servlet.context-path:}")
    private String contextPath;

    @Value("${spring.application.name:system}")
    private String applicationName;

    @Value("${spring.application.version:0.0.0}")
    private String appVersion;

    @Value("${miosen.release-id:${spring.application.version:0.0.0}}")
    private String releaseId;

    @Value("${miosen.deploy.integrated:false}")
    private boolean integrated;

    /**
     * 服务名的唯一规范形式。接口登记、策略缓存和网关解析统一使用小写服务名，
     * 避免 spring.application.name 大小写不一致（如 Messaging/Payment）时，
     * 接口登记与策略查询落到不同的键上。
     */
    private String normalizedServiceName() {
        return ApiAccessPolicyCache.normalizeServiceName(applicationName);
    }

    private String serviceNameForPath(String path) {
        String serviceName = normalizedServiceName();
        return integrated ? CoreApiNamespace.serviceNameForPath(path, serviceName) : serviceName;
    }

    public int syncApis() {
        Map<String, List<Api>> apisByService = discoverApis();
        if (!integrated) {
            String serviceName = normalizedServiceName();
            return syncService(serviceName, apisByService.getOrDefault(serviceName, List.of()));
        }
        return apisByService.entrySet().stream()
                .mapToInt(entry -> syncService(entry.getKey(), entry.getValue()))
                .sum();
    }

    private Map<String, List<Api>> discoverApis() {
        Map<String, List<Api>> apisByService = new LinkedHashMap<>();
        for (Map.Entry<RequestMappingInfo, HandlerMethod> entry : handlerMapping.getHandlerMethods().entrySet()) {
            RequestMappingInfo info = entry.getKey();
            HandlerMethod handler = entry.getValue();
            Set<RequestMethod> methods = info.getMethodsCondition().getMethods();
            if (methods.isEmpty()) {
                methods = Set.of(RequestMethod.GET);
            }
            Set<String> patterns = info.getPatternValues();
            if (patterns.isEmpty() || isFrameworkErrorEndpoint(handler, patterns)) {
                continue;
            }
            for (RequestMethod method : methods) {
                for (String pattern : patterns) {
                    String fullPath = contextPath + pattern;
                    String serviceName = serviceNameForPath(fullPath);
                    Api api = new Api();
                    api.setServiceName(serviceName);
                    api.setHttpMethod(method.name());
                    api.setPath(fullPath);
                    api.setApiVersion(resolveApiVersion(info, handler));
                    api.setDescription(resolveOperationSummary(handler));
                    api.setModule(resolveTagName(handler));
                    api.setStatus(0);
                    api.setPermType(resolveDeclaredPermType(handler));
                    api.setIsDeprecated(isDeprecated(handler) ? 1 : 0);
                    api.setDeprecatedNote(isDeprecated(handler) ? "接口已标记 @Deprecated" : null);
                    api.setSignatureHash(buildSignatureHash(api));
                    apisByService.computeIfAbsent(serviceName, ignored -> new ArrayList<>()).add(api);
                }
            }
        }
        return apisByService;
    }

    private int syncService(String serviceName, List<Api> apis) {
        RLock lock = redissonClient.getLock("api-sync:" + serviceName);
        boolean locked = false;
        try {
            locked = lock.tryLock();
            if (!locked) {
                log.info("API同步跳过，已有实例正在同步: serviceName={}", serviceName);
                return 0;
            }

            String serviceSignature = buildServiceSignature(apis);
            ApiSyncState syncState = apiSyncStateMapper.selectOne(new LambdaQueryWrapper<ApiSyncState>()
                    .eq(ApiSyncState::getServiceName, serviceName)
                    .last("LIMIT 1"));

            if (syncState != null && isOlderRelease(releaseId, syncState.getReleaseId())) {
                log.warn("API同步跳过：当前实例版本较旧，禁止覆盖 serviceName={}, currentReleaseId={}, latestReleaseId={}", serviceName, releaseId, syncState.getReleaseId());
                return 0;
            }

            int count = deactivateMissingApis(serviceName, apis);
            // 注意：这里不能因为"接口定义签名未变化"就直接返回。
            // 注解声明的访问策略（@PublicApi / @LoginRequired）不参与签名计算，
            // 若跳过逐条比对，改了注解的老接口永远拿不到正确的 perm_type，会长期 403。
            if (syncState != null
                    && Objects.equals(syncState.getReleaseId(), releaseId)
                    && Objects.equals(syncState.getSignatureHash(), serviceSignature)) {
                log.info("接口定义未变化，继续校验访问策略 serviceName={}", serviceName);
            }

            for (Api api : apis) {
                Api existing = findExistingApi(api);
                if (existing != null) {
                    // 代码里显式声明了访问策略（@PublicApi / @LoginRequired / @RequiresInternalService）
                    // 时以声明为准，未声明的接口沿用后台在接口管理里配置的策略。
                    boolean declaresPolicy = api.getPermType() != null
                            && api.getPermType() != ApiAccessPolicyCache.PERM_TYPE_AUTHENTICATED;
                    boolean signatureSame = Objects.equals(existing.getSignatureHash(), api.getSignatureHash());
                    boolean permNeedsFix = declaresPolicy && !Objects.equals(existing.getPermType(), api.getPermType());
                    if (signatureSame && !permNeedsFix) {
                        count++;
                        continue;
                    }
                    api.setId(existing.getId());
                    if (!declaresPolicy) {
                        api.setPermType(existing.getPermType());
                    } else if (permNeedsFix) {
                        log.info("接口访问策略按注解修正：{} {} permType {} -> {}", api.getHttpMethod(), api.getPath(),
                                existing.getPermType(), api.getPermType());
                    }
                    api.setStatus(existing.getStatus());
                    updateById(api);
                } else {
                    save(api);
                }
                count++;
            }

            if (syncState == null) {
                syncState = new ApiSyncState();
                syncState.setServiceName(serviceName);
            }
            syncState.setReleaseId(releaseId);
            syncState.setAppVersion(appVersion);
            syncState.setSignatureHash(serviceSignature);
            syncState.setStatus("SYNCED");
            syncState.setSyncTime(new Date());
            if (syncState.getId() == null) {
                apiSyncStateMapper.insert(syncState);
            } else {
                apiSyncStateMapper.updateById(syncState);
            }
            return count;
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }


    /** 判断是否为 Spring Boot 内置错误端点，同步时跳过。 */
    private boolean isFrameworkErrorEndpoint(HandlerMethod handler, Set<String> patterns) {
        String beanType = handler.getBeanType().getName();
        if (beanType.contains("BasicErrorController")) {
            return true;
        }
        for (String pattern : patterns) {
            if (pattern == null) continue;
            String trimmed = pattern.replaceAll("/+$", "");
            if (trimmed.isEmpty() || "/error".equals(trimmed)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 将已经从当前服务代码中移除的接口标记为停用。
     *
     * <p>接口记录不能直接删除，因为菜单绑定、审计日志和历史策略仍需要保留它；
     * 但停用状态必须同步到共享策略缓存，防止旧接口继续被访问。管理员已经手动停用的
     * 接口不重复更新，也不在接口重新出现时自动启用。</p>
     */
    private int deactivateMissingApis(String serviceName, List<Api> discoveredApis) {
        Set<String> discoveredKeys = discoveredApis.stream()
                .map(ApiSyncService::apiIdentity)
                .collect(java.util.stream.Collectors.toSet());
        List<Api> registeredApis = list(new LambdaQueryWrapper<Api>()
                .select(Api::getId, Api::getServiceName, Api::getHttpMethod,
                        Api::getPath, Api::getApiVersion, Api::getStatus)
                .eq(Api::getServiceName, serviceName));

        int deactivated = 0;
        for (Api registeredApi : registeredApis) {
            if (!discoveredKeys.contains(apiIdentity(registeredApi))
                    && (registeredApi.getStatus() == null || registeredApi.getStatus() == 0)) {
                Api update = new Api();
                update.setId(registeredApi.getId());
                update.setStatus(1);
                updateById(update);
                deactivated++;
            }
        }
        if (deactivated > 0) {
            log.info("已停用当前服务中不存在的接口 serviceName={}, count={}", serviceName, deactivated);
        }
        return deactivated;
    }

    private Api findExistingApi(Api api) {
        // 网关和 PermissionAspect 都只根据 HTTP 方法与请求路径匹配接口，
        // 因此同一路由不能因为 api_version 不同而存在多条有效策略。
        // api_version 仅保留为接口说明字段，不参与运行时路由唯一性判断。
        LambdaQueryWrapper<Api> wrapper = new LambdaQueryWrapper<Api>()
                .eq(Api::getServiceName, api.getServiceName())
                .eq(Api::getHttpMethod, api.getHttpMethod())
                .eq(Api::getPath, api.getPath())
                .orderByDesc(Api::getId)
                .last("LIMIT 1");
        return getOne(wrapper, false);
    }

    static String apiIdentity(Api api) {
        return String.join("|",
                api.getServiceName() == null ? "" : api.getServiceName(),
                ApiAccessPolicyCache.normalizeMethod(api.getHttpMethod()),
                ApiAccessPolicyCache.normalizePath(api.getPath()));
    }

    /**
     * 刷新接口访问策略共享缓存。
     *
     * <p>每次刷新都完整替换服务 Hash，并清理已经不存在的服务键，避免接口删除或服务下线后
     * Redis 中的旧策略继续生效。</p>
     */
    public void refreshApiPolicyCache() {
        List<Api> apis = list(new LambdaQueryWrapper<Api>()
                .isNotNull(Api::getServiceName)
                .ne(Api::getServiceName, ""));
        Map<String, Map<String, String>> servicePolicies = new LinkedHashMap<>();
        Map<String, Map<String, String>> policySources = new LinkedHashMap<>();
        for (Api api : apis) {
            int policy = ApiAccessPolicyCache.policyValue(api.getStatus(), api.getPermType());
            for (String field : ApiAccessPolicyCache.policyFields(api.getHttpMethod(), api.getPath())) {
                putPolicy(servicePolicies, policySources, api, field, policy);
            }
        }
        try {
            int fieldCount = 0;
            Set<String> expectedKeys = new HashSet<>();
            for (Map.Entry<String, Map<String, String>> entry : servicePolicies.entrySet()) {
                String cacheKey = ApiAccessPolicyCache.indexKey(entry.getKey());
                expectedKeys.add(cacheKey);
                redisUtils.replaceHashWithPrefix("", cacheKey, entry.getValue());
                fieldCount += entry.getValue().size();
            }

            Set<String> cachedKeys = redisUtils.scanKeysWithPrefix("", ApiAccessPolicyCache.KEY_PREFIX + "*");
            List<String> staleKeys = cachedKeys.stream()
                    .filter(key -> !expectedKeys.contains(key))
                    .toList();
            if (!staleKeys.isEmpty()) {
                redisUtils.deleteRawKeys(staleKeys);
                log.info("已清理失效接口访问策略缓存，键数={}", staleKeys.size());
            }
            log.info("接口访问策略已刷新到共享 Redis，服务数={}, 接口={}, 策略字段={}",
                    servicePolicies.size(), apis.size(), fieldCount);
        } catch (Exception e) {
            log.error("刷新共享接口访问策略失败，未完成刷新的服务将按拒绝策略处理", e);
            throw new IllegalStateException("共享接口访问策略刷新失败", e);
        }
    }

    public List<Long> findMenuIdsByMethodAndPath(String method, String path) {
        // 直连模式也必须支持 /resource/{id} 这类接口。先按运行时规则解析唯一
        // 路由，再读取它的菜单关系，避免历史重复路由把两套权限并在一起。
        return bestMatchingApis(method, path).stream()
                .flatMap(api -> baseMapper.findMenuIdsByMethodAndPath(
                                api.getServiceName(), api.getHttpMethod(), api.getPath()).stream())
                .distinct()
                .toList();
    }

    public int getPermType(String method, String path) {
        String serviceName = serviceNameForPath(path);
        try {
            List<Object> cachedValues = redisUtils.hMultiGetWithPrefix("",
                    ApiAccessPolicyCache.indexKey(serviceName),
                    ApiAccessPolicyCache.lookupFields(method, path).stream().map(value -> (Object) value).toList());
            if (cachedValues == null) {
                cachedValues = List.of();
            }
            for (Object cachedValue : cachedValues) {
                if (cachedValue != null) {
                    return ApiAccessPolicyCache.parsePolicy(cachedValue.toString());
                }
            }
        } catch (Exception e) {
            log.warn("从共享 Redis 读取接口策略失败: {} {} {} - {}", applicationName, method, path, e.getMessage());
        }
        int result = bestMatchingApis(method, path).stream()
                .findFirst()
                .map(api -> ApiAccessPolicyCache.policyValue(api.getStatus(), api.getPermType()))
                .orElse(ApiAccessPolicyCache.POLICY_DISABLED);
        try {
            Map<String, String> refresh = new LinkedHashMap<>();
            for (String field : ApiAccessPolicyCache.policyFields(method, path)) {
                refresh.put(field, String.valueOf(result));
            }
            redisUtils.hPutAllWithPrefix("", ApiAccessPolicyCache.indexKey(serviceName), refresh);
        } catch (Exception e) {
            log.warn("写入共享 Redis 接口策略失败: {} {} {} - {}", applicationName, method, path, e.getMessage());
        }
        return result;
    }

    /**
     * 查询当前服务可能匹配请求路径的接口候选，结果按精确路径、通配路径和接口 ID 优先级排序。
     */
    private List<Api> matchingApis(String method, String path) {
        List<String> lookupFields = ApiAccessPolicyCache.lookupFields(method, path);
        return list(new LambdaQueryWrapper<Api>()
                        .eq(Api::getServiceName, serviceNameForPath(path))
                        .eq(Api::getHttpMethod, ApiAccessPolicyCache.normalizeMethod(method))
                        .orderByDesc(Api::getId))
                .stream()
                .filter(api -> ApiAccessPolicyCache.policyFields(api.getHttpMethod(), api.getPath()).stream()
                        .anyMatch(lookupFields::contains))
                .sorted(Comparator
                        .comparingInt((Api api) -> pathMatchRank(api, lookupFields))
                        .thenComparing(Api::getId, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    /**
     * 只接受唯一的最高优先级路由。出现同方法同路径的历史重复记录时，
     * 权限一致就取最新记录；权限冲突时拒绝访问，不能由记录 ID 或数据库返回顺序决定最终权限。
     */
    private List<Api> bestMatchingApis(String method, String path) {
        List<Api> candidates = matchingApis(method, path);
        if (candidates.isEmpty()) {
            return List.of();
        }
        List<String> lookupFields = ApiAccessPolicyCache.lookupFields(method, path);
        int bestRank = pathMatchRank(candidates.getFirst(), lookupFields);
        List<Api> best = candidates.stream()
                .filter(api -> pathMatchRank(api, lookupFields) == bestRank)
                .toList();
        if (best.size() > 1) {
            Set<String> identities = best.stream()
                    .map(ApiSyncService::apiIdentity)
                    .collect(java.util.stream.Collectors.toSet());
            Set<Integer> policies = best.stream()
                    .map(api -> ApiAccessPolicyCache.policyValue(api.getStatus(), api.getPermType()))
                    .collect(java.util.stream.Collectors.toSet());
            if (identities.size() > 1 || policies.size() > 1) {
                log.error("检测到冲突接口策略，拒绝处理请求: service={}, method={}, path={}, apiIds={}",
                        applicationName, method, path, best.stream().map(Api::getId).toList());
                return List.of();
            }
            log.warn("检测到重复接口登记，权限一致，使用最新记录: service={}, method={}, path={}, apiIds={}",
                    applicationName, method, path, best.stream().map(Api::getId).toList());
            return List.of(best.getFirst());
        }
        return best;
    }

    /**
     * 同一个 Redis 策略字段只能由一条接口记录提供。若旧数据存在冲突，缓存
     * 显式写入禁用策略，网关和下游服务都会按拒绝处理，而不是随机覆盖。
     */
    private void putPolicy(Map<String, Map<String, String>> servicePolicies,
                           Map<String, Map<String, String>> policySources,
                           Api api, String field, int policy) {
        String serviceName = ApiAccessPolicyCache.normalizeServiceName(api.getServiceName());
        Map<String, String> policies = servicePolicies.computeIfAbsent(serviceName,
                ignored -> new LinkedHashMap<>());
        Map<String, String> sources = policySources.computeIfAbsent(serviceName,
                ignored -> new LinkedHashMap<>());
        String source = apiIdentity(api) + "#" + api.getId();
        String existingSource = sources.putIfAbsent(field, source);
        String existingPolicy = policies.putIfAbsent(field, String.valueOf(policy));
        if (existingSource == null || existingPolicy == null) {
            return;
        }
        if (String.valueOf(ApiAccessPolicyCache.POLICY_DISABLED).equals(existingPolicy)) {
            return;
        }
        if (existingPolicy.equals(String.valueOf(policy))) {
            // 同一路由被重复登记但权限一致，不能因为历史脏数据把接口整体禁用。
            log.warn("检测到重复接口登记，权限一致，保留有效策略: service={}, field={}, apiIds={} / {}",
                    serviceName, field, existingSource, source);
            return;
        }
        policies.put(field, String.valueOf(ApiAccessPolicyCache.POLICY_DISABLED));
        log.error("检测到冲突接口策略，已禁用缓存字段: service={}, field={}, apiIds={} / {}",
                serviceName, field, existingSource, source);
    }

    private int pathMatchRank(Api api, List<String> lookupFields) {
        Set<String> apiFields = ApiAccessPolicyCache.policyFields(api.getHttpMethod(), api.getPath());
        for (int index = 0; index < lookupFields.size(); index++) {
            if (apiFields.contains(lookupFields.get(index))) {
                return index;
            }
        }
        return Integer.MAX_VALUE;
    }

    public List<String> listServiceNames() {
        // 服务名在 sys_api 中存在大小写混用（如 Messaging/system），对外统一小写并排序，
        // 避免前端下拉按小写匹配时漏项。
        return list(new LambdaQueryWrapper<Api>()
                        .select(Api::getServiceName)
                        .isNotNull(Api::getServiceName)
                        .ne(Api::getServiceName, ""))
                .stream()
                .map(Api::getServiceName)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(name -> !name.isEmpty())
                .map(name -> name.toLowerCase(java.util.Locale.ROOT))
                .distinct()
                .sorted()
                .toList();
    }

    public Page<Api> pageApis(Page<Api> page, LambdaQueryWrapper<Api> wrapper) {
        return this.page(page, wrapper);
    }

    public List<Api> listActiveApis() {
        return list(new LambdaQueryWrapper<Api>()
                .eq(Api::getStatus, 0)
                .orderByAsc(Api::getModule)
                .orderByAsc(Api::getPath));
    }

    public boolean updateApi(Api api) {
        return updateById(api);
    }

    private String resolveApiVersion(RequestMappingInfo info, HandlerMethod handler) {
        try {
            Object versionCondition = info.getClass().getMethod("getVersionCondition").invoke(info);
            if (versionCondition != null) {
                String text = versionCondition.toString();
                if (text != null) {
                    String normalized = text.trim();
                    // Spring 未配置版本条件时会输出 []；把它写入数据库会与旧的
                    // NULL/default 记录并存，最终让同一路由产生多条授权策略。
                    if (!normalized.isBlank()
                            && !"[]".equals(normalized)
                            && !"{}".equals(normalized)
                            && !"null".equalsIgnoreCase(normalized)) {
                        if (normalized.startsWith("[") && normalized.endsWith("]")) {
                            normalized = normalized.substring(1, normalized.length() - 1).trim();
                        }
                        if (!normalized.isBlank()) {
                            return normalized;
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }
        RequestMapping requestMapping = handler.getMethodAnnotation(RequestMapping.class);
        if (requestMapping != null && requestMapping.version() != null && !requestMapping.version().isBlank()) {
            return requestMapping.version();
        }
        return DEFAULT_API_VERSION;
    }

    /**
     * 解析控制器显式声明的访问策略。
     *
     * 1. @PublicApi：未登录可访问，perm_type = 2
     * 2. @RequiresInternalService / @LoginRequired：登录即可，perm_type = 1
     *    （前者额外由切面校验服务间签名，后者用于个人中心等自助接口）
     * 3. 其余：perm_type = 0，必须在接口管理中绑定菜单
     */
    private int resolveDeclaredPermType(HandlerMethod handler) {
        if (handler.hasMethodAnnotation(com.eighteenChen.framework.security.annotation.PublicApi.class)
                || handler.getBeanType().isAnnotationPresent(com.eighteenChen.framework.security.annotation.PublicApi.class)) {
            return ApiAccessPolicyCache.PERM_TYPE_PUBLIC;
        }
        if (handler.hasMethodAnnotation(com.eighteenChen.framework.security.annotation.LoginRequired.class)
                || handler.getBeanType().isAnnotationPresent(com.eighteenChen.framework.security.annotation.LoginRequired.class)) {
            return ApiAccessPolicyCache.PERM_TYPE_LOGIN_REQUIRED;
        }
        if (handler.hasMethodAnnotation(com.eighteenChen.framework.security.annotation.RequiresInternalService.class)
                || handler.getBeanType().isAnnotationPresent(com.eighteenChen.framework.security.annotation.RequiresInternalService.class)) {
            return ApiAccessPolicyCache.PERM_TYPE_LOGIN_REQUIRED;
        }
        return ApiAccessPolicyCache.PERM_TYPE_AUTHENTICATED;
    }

    private boolean isDeprecated(HandlerMethod handler) {
        return handler.hasMethodAnnotation(Deprecated.class)
                || handler.getBeanType().isAnnotationPresent(Deprecated.class);
    }

    private String resolveOperationSummary(HandlerMethod handler) {
        try {
            Class<?> operationClass = Class.forName("io.swagger.v3.oas.annotations.Operation");
            java.lang.annotation.Annotation annotation = handler.getMethodAnnotation((Class) operationClass);
            if (annotation != null) {
                Object summary = operationClass.getMethod("summary").invoke(annotation);
                if (summary instanceof String str && !str.isBlank()) {
                    return str;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private String resolveTagName(HandlerMethod handler) {
        try {
            Class<?> tagClass = Class.forName("io.swagger.v3.oas.annotations.tags.Tag");
            java.lang.annotation.Annotation annotation = handler.getBeanType().getAnnotation((Class) tagClass);
            if (annotation != null) {
                Object name = tagClass.getMethod("name").invoke(annotation);
                if (name instanceof String str && !str.isBlank()) {
                    return str;
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private String buildSignatureHash(Api api) {
        String payload = String.join("|",
                api.getServiceName() != null ? api.getServiceName() : "",
                api.getHttpMethod() != null ? api.getHttpMethod() : "",
                api.getPath() != null ? api.getPath() : "",
                api.getApiVersion() != null ? api.getApiVersion() : "",
                api.getDescription() != null ? api.getDescription() : "",
                api.getModule() != null ? api.getModule() : "",
                String.valueOf(api.getIsDeprecated() != null ? api.getIsDeprecated() : 0),
                api.getDeprecatedNote() != null ? api.getDeprecatedNote() : ""
        );
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            return String.valueOf(payload.hashCode());
        }
    }

    private String buildServiceSignature(List<Api> apis) {
        return buildSignatureHash(apis.stream()
                .sorted(Comparator.comparing(Api::getHttpMethod)
                        .thenComparing(Api::getPath)
                        .thenComparing(api -> api.getApiVersion() != null ? api.getApiVersion() : ""))
                .reduce(new Api(), (acc, api) -> {
                    acc.setServiceName(api.getServiceName());
                    acc.setDescription((acc.getDescription() == null ? "" : acc.getDescription()) + buildSignatureHash(api));
                    return acc;
                }));
    }

    private boolean isOlderRelease(String currentReleaseId, String latestReleaseId) {
        if (currentReleaseId == null || latestReleaseId == null) {
            return false;
        }
        return currentReleaseId.compareTo(latestReleaseId) < 0;
    }
}
