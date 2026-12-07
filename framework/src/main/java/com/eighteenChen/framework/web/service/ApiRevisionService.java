package com.eighteenChen.framework.web.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.ManagementEntity.Api;
import com.eighteenChen.ManagementEntity.ApiRevision;
import com.eighteenChen.ManagementEntity.ApiVersionRoute;
import com.eighteenChen.mapper.ApiRevisionMapper;
import io.swagger.v3.core.util.Json;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class ApiRevisionService {
    private final ApiRevisionMapper mapper;
    private final ApiContractService contracts;

    public Page<ApiRevision> history(Long apiId, long page, long size) {
        return mapper.selectPage(new Page<>(Math.max(1, page), Math.min(50, Math.max(1, size))),
                new LambdaQueryWrapper<ApiRevision>().eq(ApiRevision::getApiId, apiId).orderByDesc(ApiRevision::getRevision));
    }

    /** 与接口更新共用事务及服务锁，只有定义改变才创建修订。 */
    public void record(Api current, Api previous, String event, String release, String appVersion, long generation) {
        boolean baseline = previous != null && (previous.getRevision() == null || previous.getRevision() == 0);
        if (event == null && !baseline && previous != null
                && Objects.equals(current.getSignatureHash(), previous.getSignatureHash())
                && Objects.equals(current.getContractHash(), previous.getContractHash())) return;
        if (event != null) current.setChangeType(event);
        Map<String, Object> snapshot = snapshot(current);
        String json = contracts.canonical(snapshot);
        Long apiId = current instanceof ApiVersionRoute route ? route.getApiId() : current.getId();
        ApiRevision latest = mapper.selectOne(new LambdaQueryWrapper<ApiRevision>().eq(ApiRevision::getApiId, apiId)
                .select(ApiRevision.class, field -> true).orderByDesc(ApiRevision::getRevision).last("LIMIT 1"));
        ApiRevision last = mapper.selectOne(new LambdaQueryWrapper<ApiRevision>().eq(ApiRevision::getApiId, apiId)
                .eq(ApiRevision::getApiVersion, current.getApiVersion())
                .select(ApiRevision.class, field -> true).orderByDesc(ApiRevision::getRevision).last("LIMIT 1"));
        String type = event != null ? event : previous == null ? "ADDED" : baseline ? "BASELINE"
                : !Objects.equals(current.getContractHash(), previous.getContractHash())
                ? contracts.compatibility(previous.getContractJson(), current.getContractJson()) : "METADATA";
        long number = latest == null ? 1 : latest.getRevision() + 1;
        ApiRevision revision = new ApiRevision();
        revision.setApiId(apiId);
        revision.setApiVersion(current.getApiVersion());
        revision.setRevision(number);
        revision.setChangeType(type);
        revision.setReleaseId(release);
        revision.setAppVersion(appVersion);
        revision.setGeneration(generation);
        revision.setSummary(summary(type));
        revision.setSnapshotJson(json);
        revision.setDiffJson(contracts.canonical(last == null ? List.of() : contracts.differences(last.getSnapshotJson(), json)));
        revision.setTenantId(0L);
        mapper.insert(revision);
        current.setRevision(number);
        current.setChangeType(type);
        current.setChangedAt(new Date());
    }

    public Map<String, Object> snapshot(Api api) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("service", api.getServiceName());
        result.put("method", api.getHttpMethod());
        result.put("path", api.getPath());
        result.put("apiVersion", api.getApiVersion());
        result.put("name", api.getDescription());
        result.put("module", api.getModule());
        result.put("deprecated", api.getIsDeprecated());
        result.put("deprecatedNote", api.getDeprecatedNote());
        result.put("present", !"REMOVED".equals(api.getChangeType()));
        // Boot 4 默认 Jackson 3，不能把 Jackson 2 JsonNode 当普通响应对象返回。
        try { result.put("contract", api.getContractJson() == null ? null : Json.mapper().readValue(api.getContractJson(), Object.class)); }
        catch (Exception error) { throw new IllegalStateException("接口定义读取失败", error); }
        return result;
    }

    private String summary(String type) {
        return switch (type) {
            case "BASELINE" -> "建立现有接口定义基线";
            case "ADDED" -> "新增运行定义，既有逻辑接口沿用原菜单授权";
            case "METADATA" -> "接口说明、业务版本或弃用信息变更";
            case "COMPATIBLE" -> "接口结构变更，未发现不兼容项";
            case "BREAKING" -> "接口结构存在不兼容变更，需检查调用方";
            case "REVIEW" -> "接口结构已变更，兼容性需人工检查";
            case "REMOVED" -> "当前业务版本已移除定义，其他版本与统一菜单关系保留";
            case "RESTORED" -> "运行定义重新出现，沿用逻辑接口的当前权限与菜单关系";
            default -> type;
        };
    }
}
