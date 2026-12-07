package com.eighteenChen.framework.web.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.ManagementEntity.Api;
import com.eighteenChen.ManagementEntity.ApiSyncState;
import com.eighteenChen.ManagementEntity.ApiVersionRoute;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.security.api.ApiAccessPolicyCache;
import com.eighteenChen.framework.security.api.ApiVersionProperties;
import com.eighteenChen.framework.security.api.ApiVersions;
import com.eighteenChen.framework.web.config.CoreApiNamespace;
import com.eighteenChen.mapper.ApiMapper;
import com.eighteenChen.mapper.ApiSyncStateMapper;
import com.eighteenChen.mapper.ApiVersionRouteMapper;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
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
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class ApiSyncService extends ServiceImpl<ApiMapper, Api> {

    @Resource
    private ApiVersionProperties apiVersions = new ApiVersionProperties();

    private record ApiScope(String serviceName, String version) {}
    private record Candidate(RequestMappingInfo mapping, HandlerMethod handler, String method,
                             String path, String declaredVersion) {}

    @Resource(name = "requestMappingHandlerMapping")
    private RequestMappingHandlerMapping handlerMapping;

    @Resource
    private RedissonClient redissonClient;

    @Resource
    private ApiSyncStateMapper apiSyncStateMapper;

    @Resource
    private ApiVersionRouteMapper routeMapper;

    @Resource
    private RedisUtils redisUtils;

    @Resource
    private ApiContractService contracts;

    @Resource
    private ApiRevisionService revisions;

    @Resource
    private PlatformTransactionManager transactionManager;

    @Value("${miosen.sys-api.sync.generation:0}")
    private long generation;

    @Value("${server.servlet.context-path:}")
    private String contextPath;

    @Value("${spring.application.name:system}")
    private String applicationName;

    @Value("${CORE_APP_VERSION:${spring.application.version:0.0.0}}")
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
        Map<ApiScope, List<Api>> apisByService;
        try {
            apisByService = discoverApis();
        } catch (RuntimeException error) {
            for (String version : apiVersions.servedVersions()) recordFailure(normalizedServiceName(), version, error);
            throw error;
        }
        if (apisByService.isEmpty()) throw new IllegalStateException("接口扫描结果为空，已保留现有目录");
        return apisByService.entrySet().stream()
                .mapToInt(entry -> syncService(entry.getKey().serviceName(), entry.getKey().version(), entry.getValue()))
                .sum();
    }

    private Map<ApiScope, List<Api>> discoverApis() {
        Map<ApiScope, Map<String, Candidate>> selected = new LinkedHashMap<>();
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
                    String declared = declaredApiVersion(info);
                    for (String version : apiVersions.servedVersions()) {
                        ApiScope scope = new ApiScope(serviceName, version);
                        Map<String, Candidate> routes = selected.computeIfAbsent(scope, ignored -> new LinkedHashMap<>());
                        if (declared != null && ApiVersions.compare(versionBase(declared), version) > 0) continue;
                        String route = method.name() + " " + fullPath;
                        Candidate candidate = new Candidate(info, handler, method.name(), fullPath, declared);
                        Candidate previous = routes.get(route);
                        int rank = previous == null ? 1 : compareDeclarations(declared, previous.declaredVersion());
                        if (rank == 0) {
                            throw new IllegalStateException("同一版本路由存在多个处理器，无法独立授权："
                                    + serviceName + "|" + version + "|" + route);
                        }
                        if (rank > 0) routes.put(route, candidate);
                    }
                }
            }
        }
        Map<ApiScope, List<Api>> apisByService = new LinkedHashMap<>();
        selected.forEach((scope, routes) -> {
            List<Api> apis = new ArrayList<>();
            for (Candidate candidate : routes.values()) {
                String declared = candidate.declaredVersion();
                // 与 Spring 一致：先选最高版本；固定版本不匹配时不得退回较低的基线处理器。
                if (declared != null && !declared.endsWith("+")
                        && ApiVersions.compare(versionBase(declared), scope.version()) != 0) continue;
                HandlerMethod handler = candidate.handler();
                Api api = new Api();
                api.setServiceName(scope.serviceName());
                api.setHttpMethod(candidate.method());
                api.setPath(candidate.path());
                api.setApiVersion(scope.version());
                api.setDescription(resolveOperationSummary(handler));
                api.setModule(resolveTagName(handler));
                api.setStatus(0);
                api.setPermType(resolveDeclaredPermType(handler));
                api.setIsDeprecated(isDeprecated(handler) ? 1 : 0);
                api.setDeprecatedNote(isDeprecated(handler) ? "接口已标记 @Deprecated" : "");
                api.setContractJson(contracts.describe(candidate.mapping(), handler, candidate.method(), candidate.path()));
                api.setContractHash(contracts.hash(api.getContractJson()));
                api.setSignatureHash(buildSignatureHash(api));
                apis.add(api);
            }
            apisByService.put(scope, apis);
        });
        return apisByService;
    }

    private int syncService(String serviceName, String apiVersion, List<Api> apis) {
        // 同服务不同版本也会更新同一个逻辑接口及修订序号，必须共用服务锁。
        RLock lock = redissonClient.getLock("api-sync:" + serviceName);
        boolean locked = false;
        try {
            locked = lock.tryLock(30, TimeUnit.SECONDS);
            if (!locked) {
                throw new IllegalStateException("等待接口同步锁超时：" + serviceName + "|" + apiVersion);
            }

            if (apis.isEmpty()) throw new IllegalStateException("接口扫描结果为空，已保留现有目录");
            return new TransactionTemplate(transactionManager).execute(status -> persistService(serviceName, apiVersion, apis));
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("等待接口同步被中断", interrupted);
        } catch (RuntimeException error) {
            recordFailure(serviceName, apiVersion, error);
            throw error;
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private int persistService(String serviceName, String apiVersion, List<Api> apis) {
        ApiSyncState state = syncState(serviceName, apiVersion);
        String rejection = ApiReleasePolicy.rejection(generation, releaseId, state);
        if (rejection != null) throw new IllegalStateException(rejection);
        String signature = buildServiceSignature(apis);
        if (generation > 0 && state != null && Objects.equals(state.getGeneration(), generation)
                && state.getSignatureHash() != null && !Objects.equals(signature, state.getSignatureHash())) {
            throw new IllegalStateException("同一部署批次的接口定义不同，请为新发布分配更高批次");
        }
        for (Api api : apis) {
            Api logical = findExistingApi(api);
            if (logical == null) {
                api.setTenantId(0L);
                requireWrite(save(api));
                logical = api;
            }
            ApiVersionRoute previous = routeMapper.selectOne(new LambdaQueryWrapper<ApiVersionRoute>()
                    .select(ApiVersionRoute.class, field -> true)
                    .eq(ApiVersionRoute::getApiId, logical.getId()).eq(ApiVersionRoute::getApiVersion, apiVersion));
            boolean restored = previous != null && "REMOVED".equals(previous.getChangeType());
            boolean changed = previous == null || previous.getRevision() == null || previous.getRevision() == 0 || restored
                    || !Objects.equals(previous.getSignatureHash(), api.getSignatureHash())
                    || !Objects.equals(previous.getContractHash(), api.getContractHash());
            if (!changed) continue;
            ApiVersionRoute current = new ApiVersionRoute();
            org.springframework.beans.BeanUtils.copyProperties(api, current, "id", "version");
            current.setApiId(logical.getId());
            current.setTenantId(0L);
            if (previous != null) {
                current.setId(previous.getId());
                current.setVersion(previous.getVersion());
                current.setRevision(previous.getRevision());
            }
            revisions.record(current, previous, restored ? "RESTORED" : null, releaseId, appVersion, generation);
            requireWrite(previous == null ? routeMapper.insert(current) == 1 : routeMapper.updateById(current) == 1);
        }
        deactivateMissingApis(serviceName, apiVersion, apis);
        routeMapper.selectList(new LambdaQueryWrapper<ApiVersionRoute>()
                        .eq(ApiVersionRoute::getServiceName, serviceName).eq(ApiVersionRoute::getApiVersion, apiVersion))
                .stream().map(ApiVersionRoute::getApiId).distinct().forEach(this::refreshLogicalDefinition);
        if (state == null) {
            state = new ApiSyncState();
            state.setServiceName(serviceName);
            state.setApiVersion(apiVersion);
            state.setTenantId(0L);
        }
        state.setReleaseId(releaseId);
        state.setAppVersion(appVersion);
        state.setGeneration(generation);
        state.setSignatureHash(signature);
        state.setStatus("SYNCED");
        state.setSyncTime(new Date());
        state.setLastAttemptTime(new Date());
        state.setLastAttemptReleaseId(releaseId);
        state.setLastError("");
        state.setApiCount(apis.size());
        if (state.getId() == null) apiSyncStateMapper.insert(state);
        else requireWrite(apiSyncStateMapper.updateById(state) == 1);
        return apis.size();
    }

    private ApiSyncState syncState(String service, String apiVersion) {
        return apiSyncStateMapper.selectOne(new LambdaQueryWrapper<ApiSyncState>()
                .eq(ApiSyncState::getServiceName, service).eq(ApiSyncState::getApiVersion, apiVersion).last("LIMIT 1"));
    }

    private void requireWrite(boolean success) {
        if (!success) throw new IllegalStateException("接口目录已被其他操作修改，本次同步已回滚，请重试");
    }

    private void recordFailure(String service, String apiVersion, RuntimeException error) {
        try {
            ApiSyncState state = syncState(service, apiVersion);
            if (state == null) {
                state = new ApiSyncState();
                state.setServiceName(service);
                state.setApiVersion(apiVersion);
                state.setTenantId(0L);
            }
            state.setStatus("FAILED");
            state.setLastAttemptReleaseId(releaseId);
            state.setLastAttemptTime(new Date());
            String message = error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
            state.setLastError(message.substring(0, Math.min(500, message.length())));
            if (state.getId() == null) apiSyncStateMapper.insert(state);
            else apiSyncStateMapper.updateById(state);
        } catch (RuntimeException recordingError) { log.error("接口同步失败状态写入失败 service={}", service, recordingError); }
    }

    public List<ApiSyncState> listSyncStates() {
        return apiSyncStateMapper.selectList(new LambdaQueryWrapper<ApiSyncState>()
                .orderByAsc(ApiSyncState::getServiceName).orderByAsc(ApiSyncState::getApiVersion));
    }

    public Map<String, Object> definition(Long id) {
        return definition(id, null);
    }

    public Map<String, Object> definition(Long id, String apiVersion) {
        Api api = getOne(new LambdaQueryWrapper<Api>().select(Api.class, field -> true).eq(Api::getId, id), false);
        if (api == null) throw new com.eighteenChen.framework.common.exception.NotFoundException("接口不存在");
        List<ApiVersionRoute> versions = routeMapper.selectList(new LambdaQueryWrapper<ApiVersionRoute>()
                .select(ApiVersionRoute.class, field -> true).eq(ApiVersionRoute::getApiId, id));
        String requested = apiVersion == null ? api.getApiVersion() : ApiVersions.normalize(apiVersion);
        Api definition = versions.stream().filter(route -> route.getApiVersion().equals(requested)).findFirst().orElse(null);
        if (definition == null) throw new com.eighteenChen.framework.common.exception.NotFoundException("接口版本不存在");
        return Map.of("definition", revisions.snapshot(definition), "menus", baseMapper.findLinkedMenus(id),
                "versions", versions.stream().sorted((left, right) -> ApiVersions.compare(right.getApiVersion(), left.getApiVersion()))
                        .map(route -> Map.of("apiVersion", route.getApiVersion(), "removed", "REMOVED".equals(route.getChangeType()))).toList());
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
    private int deactivateMissingApis(String serviceName, String apiVersion, List<Api> discoveredApis) {
        Set<String> discoveredKeys = discoveredApis.stream()
                .map(ApiSyncService::apiIdentity)
                .collect(java.util.stream.Collectors.toSet());
        List<ApiVersionRoute> registeredApis = routeMapper.selectList(new LambdaQueryWrapper<ApiVersionRoute>()
                .eq(ApiVersionRoute::getApiVersion, apiVersion)
                .select(ApiVersionRoute.class, field -> true)
                .eq(ApiVersionRoute::getServiceName, serviceName));

        int deactivated = 0;
        for (ApiVersionRoute registeredApi : registeredApis) {
            if (!discoveredKeys.contains(apiIdentity(registeredApi)) && !"REMOVED".equals(registeredApi.getChangeType())) {
                Api previous = new Api();
                org.springframework.beans.BeanUtils.copyProperties(registeredApi, previous);
                registeredApi.setChangeType("REMOVED");
                registeredApi.setStatus(1);
                revisions.record(registeredApi, previous, "REMOVED", releaseId, appVersion, generation);
                requireWrite(routeMapper.updateById(registeredApi) == 1);
                deactivated++;
            }
        }
        if (deactivated > 0) {
            log.info("已停用当前服务中不存在的接口 serviceName={}, count={}", serviceName, deactivated);
        }
        return deactivated;
    }

    private Api findExistingApi(Api api) {
        LambdaQueryWrapper<Api> wrapper = new LambdaQueryWrapper<Api>()
                .select(Api.class, field -> true)
                .eq(Api::getServiceName, api.getServiceName())
                .eq(Api::getHttpMethod, api.getHttpMethod())
                .eq(Api::getPath, api.getPath())
                .orderByDesc(Api::getId)
                .last("LIMIT 1");
        return getOne(wrapper, false);
    }

    private void refreshLogicalDefinition(Long apiId) {
        Api logical = getOne(new LambdaQueryWrapper<Api>().select(Api.class, field -> true).eq(Api::getId, apiId), false);
        List<ApiVersionRoute> versions = routeMapper.selectList(new LambdaQueryWrapper<ApiVersionRoute>()
                .select(ApiVersionRoute.class, field -> true).eq(ApiVersionRoute::getApiId, apiId));
        if (logical == null || versions.isEmpty()) return;
        ApiVersionRoute latest = versions.stream().filter(route -> !"REMOVED".equals(route.getChangeType()))
                .max((left, right) -> ApiVersions.compare(left.getApiVersion(), right.getApiVersion())).orElse(null);
        ApiVersionRoute latestChange = versions.stream().max(Comparator.comparingLong(
                route -> route.getRevision() == null ? 0 : route.getRevision())).orElseThrow();
        long revision = latestChange.getRevision() == null ? 0 : latestChange.getRevision();
        if (latest == null) {
            if ("REMOVED".equals(logical.getChangeType()) && Objects.equals(logical.getRevision(), revision)) return;
            logical.setStatus(1);
            logical.setChangeType("REMOVED");
        } else {
            if (Objects.equals(logical.getRevision(), revision)
                    && Objects.equals(logical.getSignatureHash(), latest.getSignatureHash())
                    && Objects.equals(logical.getContractHash(), latest.getContractHash())) return;
            org.springframework.beans.BeanUtils.copyProperties(latest, logical, "id", "version", "apiId",
                    "status", "permType", "tenantId", "createBy", "createTime", "updateBy", "updateTime", "isDeleted",
                    "changeType", "changedAt");
            logical.setChangeType("REMOVED".equals(latestChange.getChangeType()) ? "VERSION_REMOVED" : latestChange.getChangeType());
        }
        logical.setChangedAt(latestChange.getChangedAt());
        logical.setRevision(revision);
        requireWrite(updateById(logical));
    }

    static String apiIdentity(Api api) {
        return String.join("|",
                ApiAccessPolicyCache.normalizeServiceName(api.getServiceName()),
                ApiAccessPolicyCache.normalizeMethod(api.getHttpMethod()),
                ApiAccessPolicyCache.normalizePath(api.getPath()),
                api.getApiVersion() == null ? ApiVersions.DEFAULT : ApiVersions.normalize(api.getApiVersion()));
    }

    /**
     * 刷新接口访问策略共享缓存。
     *
     * <p>每次刷新都完整替换服务 Hash，并清理已经不存在的服务键，避免接口删除或服务下线后
     * Redis 中的旧策略继续生效。</p>
     */
    public void refreshApiPolicyCache() {
        RLock lock = redissonClient.getLock("api-policy-refresh");
        boolean locked = false;
        try {
            locked = lock.tryLock(30, TimeUnit.SECONDS);
            if (!locked) throw new IllegalStateException("等待接口策略刷新超时");
            refreshApiPolicyCacheLocked();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("等待接口策略刷新被中断", interrupted);
        } finally {
            if (locked && lock.isHeldByCurrentThread()) lock.unlock();
        }
    }

    private void refreshApiPolicyCacheLocked() {
        List<Api> apis = list(new LambdaQueryWrapper<Api>()
                .isNotNull(Api::getServiceName)
                .ne(Api::getServiceName, ""));
        Map<String, Map<String, String>> servicePolicies = new LinkedHashMap<>();
        Map<String, Map<String, String>> policySources = new LinkedHashMap<>();
        Map<Long, Api> logicalApis = apis.stream().collect(java.util.stream.Collectors.toMap(Api::getId, api -> api));
        for (ApiVersionRoute route : routeMapper.selectList(new LambdaQueryWrapper<>())) {
            Api api = logicalApis.get(route.getApiId());
            if (api == null) continue;
            int policy = "REMOVED".equals(route.getChangeType()) ? ApiAccessPolicyCache.POLICY_DISABLED
                    : ApiAccessPolicyCache.policyValue(api.getStatus(), api.getPermType());
            for (String field : ApiAccessPolicyCache.policyFields(route.getHttpMethod(), route.getPath(), route.getApiVersion())) {
                putPolicy(servicePolicies, policySources, route, field, policy);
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
        return findMenuIdsByMethodAndPath(method, path, apiVersions.getDefaultVersion());
    }

    public List<Long> findMenuIds(HttpServletRequest request) {
        return findMenuIdsByMethodAndPath(request.getMethod(), request.getRequestURI(), requestVersion(request));
    }

    public List<Long> findMenuIdsByMethodAndPath(String method, String path, String apiVersion) {
        // 直连模式也必须支持 /resource/{id} 这类接口。先按运行时规则解析唯一
        // 路由，再读取它的菜单关系，避免历史重复路由把两套权限并在一起。
        return bestMatchingApis(method, path, ApiVersions.normalize(apiVersion)).stream()
                .flatMap(api -> baseMapper.findMenuIdsByApiId(api.getId()).stream())
                .distinct()
                .toList();
    }

    public int getPermType(String method, String path) {
        return getPermType(method, path, apiVersions.getDefaultVersion());
    }

    public int getPermType(HttpServletRequest request) {
        return getPermType(request.getMethod(), request.getRequestURI(), requestVersion(request));
    }

    public String requestVersion(HttpServletRequest request) {
        var headers = request.getHeaders(apiVersions.getHeader());
        return ApiVersions.resolve(headers == null ? List.of() : java.util.Collections.list(headers),
                apiVersions.getDefaultVersion());
    }

    public int getPermType(String method, String path, String apiVersion) {
        apiVersion = ApiVersions.normalize(apiVersion);
        String serviceName = serviceNameForPath(path);
        try {
            List<Object> cachedValues = redisUtils.hMultiGetWithPrefix("",
                    ApiAccessPolicyCache.indexKey(serviceName),
                    ApiAccessPolicyCache.lookupFields(method, path, apiVersion).stream().map(value -> (Object) value).toList());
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
        int result = bestMatchingApis(method, path, apiVersion).stream()
                .findFirst()
                .map(api -> ApiAccessPolicyCache.policyValue(api.getStatus(), api.getPermType()))
                .orElse(ApiAccessPolicyCache.POLICY_DISABLED);
        try {
            Map<String, String> refresh = new LinkedHashMap<>();
            for (String field : ApiAccessPolicyCache.policyFields(method, path, apiVersion)) {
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
    private List<Api> matchingApis(String method, String path, String apiVersion) {
        List<String> lookupFields = ApiAccessPolicyCache.lookupFields(method, path, apiVersion);
        List<Long> apiIds = routeMapper.selectList(new LambdaQueryWrapper<ApiVersionRoute>()
                        .eq(ApiVersionRoute::getServiceName, serviceNameForPath(path))
                        .eq(ApiVersionRoute::getHttpMethod, ApiAccessPolicyCache.normalizeMethod(method))
                        .eq(ApiVersionRoute::getApiVersion, apiVersion)
                        .and(query -> query.isNull(ApiVersionRoute::getChangeType).or().ne(ApiVersionRoute::getChangeType, "REMOVED")))
                .stream().map(ApiVersionRoute::getApiId).toList();
        if (apiIds.isEmpty()) return List.of();
        return list(new LambdaQueryWrapper<Api>()
                        .eq(Api::getServiceName, serviceNameForPath(path))
                        .eq(Api::getHttpMethod, ApiAccessPolicyCache.normalizeMethod(method))
                        .in(Api::getId, apiIds)
                        .orderByDesc(Api::getId))
                .stream()
                .peek(api -> api.setApiVersion(apiVersion))
                .filter(api -> ApiAccessPolicyCache.policyFields(api.getHttpMethod(), api.getPath(), api.getApiVersion()).stream()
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
    private List<Api> bestMatchingApis(String method, String path, String apiVersion) {
        List<Api> candidates = matchingApis(method, path, apiVersion);
        if (candidates.isEmpty()) {
            return List.of();
        }
        List<String> lookupFields = ApiAccessPolicyCache.lookupFields(method, path, apiVersion);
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
        Set<String> apiFields = ApiAccessPolicyCache.policyFields(api.getHttpMethod(), api.getPath(), api.getApiVersion());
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
        Page<Api> result = this.page(page, wrapper);
        attachAvailableVersions(result.getRecords());
        return result;
    }

    public List<Api> listActiveApis() {
        List<Api> result = list(new LambdaQueryWrapper<Api>()
                .eq(Api::getStatus, 0)
                .orderByAsc(Api::getModule)
                .orderByAsc(Api::getPath));
        attachAvailableVersions(result);
        return result;
    }

    private void attachAvailableVersions(List<Api> apis) {
        if (apis.isEmpty()) return;
        Map<Long, List<String>> versions = routeMapper.selectList(new LambdaQueryWrapper<ApiVersionRoute>()
                        .in(ApiVersionRoute::getApiId, apis.stream().map(Api::getId).toList())
                        .and(query -> query.isNull(ApiVersionRoute::getChangeType).or().ne(ApiVersionRoute::getChangeType, "REMOVED")))
                .stream().collect(java.util.stream.Collectors.groupingBy(ApiVersionRoute::getApiId,
                        java.util.stream.Collectors.mapping(ApiVersionRoute::getApiVersion, java.util.stream.Collectors.toList())));
        apis.forEach(api -> api.setAvailableVersions(versions.getOrDefault(api.getId(), List.of()).stream()
                .distinct().sorted(ApiVersions::compare).toList()));
    }

    public boolean updateApi(Api api) {
        return updateById(api);
    }

    public static String declaredApiVersion(RequestMappingInfo info) {
        var condition = info.getVersionCondition();
        if (condition == null || condition.isEmpty()) return null;
        String raw = condition.toString();
        return raw.substring(1, raw.length() - 1);
    }

    private static String versionBase(String declaration) {
        return declaration.endsWith("+") ? declaration.substring(0, declaration.length() - 1) : declaration;
    }

    private static int compareDeclarations(String left, String right) {
        if (left == null) return right == null ? 0 : -1;
        if (right == null) return 1;
        return ApiVersions.compare(versionBase(left), versionBase(right));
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
                api.getDeprecatedNote() != null ? api.getDeprecatedNote() : "",
                api.getContractHash() != null ? api.getContractHash() : ""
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

}
