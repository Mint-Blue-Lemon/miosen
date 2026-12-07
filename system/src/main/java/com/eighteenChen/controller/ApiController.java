package com.eighteenChen.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.ManagementEntity.Api;
import com.eighteenChen.ManagementEntity.dto.ApiDTO;
import com.eighteenChen.ManagementEntity.dto.ApiUpdateDTO;
import com.eighteenChen.ManagementEntity.query.ApiQueryVO;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.exception.ServiceException;
import com.eighteenChen.framework.common.exception.NotFoundException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.framework.web.service.ApiSyncService;
import com.eighteenChen.framework.web.service.ApiRevisionService;
import com.eighteenChen.framework.security.api.ApiVersions;
import com.eighteenChen.service.IApiService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;

@Slf4j
@Tag(name = "接口管理")
@RestController
@RequestMapping("/api")
public class ApiController {


    @Resource
    private IApiService apiService;

    @Resource
    private ApiSyncService apiSyncService;

    @Resource
    private ApiRevisionService apiRevisionService;

    @Operation(summary = "分页查询接口列表")
    @GetMapping("/page")
    public Result findPage(@Valid ApiQueryVO query) {
        LambdaQueryWrapper<Api> wrapper = new LambdaQueryWrapper<>();
        if (query.getPath() != null && !query.getPath().isEmpty()) {
            wrapper.like(Api::getPath, query.getPath());
        }
        if (query.getHttpMethod() != null && !query.getHttpMethod().isEmpty()) {
            wrapper.eq(Api::getHttpMethod, query.getHttpMethod());
        }
        if (query.getServiceName() != null && !query.getServiceName().isEmpty()) {
            wrapper.eq(Api::getServiceName, query.getServiceName());
        }
        if (query.getApiVersion() != null && !query.getApiVersion().isEmpty()) {
            wrapper.apply("EXISTS (SELECT 1 FROM sys_api_version runtime WHERE runtime.api_id=sys_api.id "
                    + "AND runtime.api_version={0} AND runtime.is_deleted=0 "
                    + "AND (runtime.change_type IS NULL OR runtime.change_type<>'REMOVED'))",
                    ApiVersions.normalize(query.getApiVersion()));
        }
        if (query.getIsDeprecated() != null) {
            wrapper.eq(Api::getIsDeprecated, query.getIsDeprecated());
        }
        if (query.getChangeType() != null && !query.getChangeType().isBlank()) {
            wrapper.eq(Api::getChangeType, query.getChangeType());
        }
        wrapper.orderByDesc(Api::getId);
        return Result.success(toApiDtoPage(apiSyncService.pageApis(new Page<>(query.getPageNum(), query.getPageSize()), wrapper)));
    }

    @Operation(summary = "查询所有接口（下拉选择用）")
    @GetMapping("/list")
    public Result findAll() {
        LambdaQueryWrapper<Api> wrapper = new LambdaQueryWrapper<Api>()
                .eq(Api::getStatus, 0)
                .orderByAsc(Api::getModule)
                .orderByAsc(Api::getPath);
        return Result.success(apiSyncService.listActiveApis().stream().map(this::toApiDTO).toList());
    }

    @Operation(summary = "查询全部服务名")
    @GetMapping("/services")
    public Result listServiceNames() {
        return Result.success(apiSyncService.listServiceNames());
    }

    @Operation(summary = "查询接口同步状态")
    @PlatformAdminOnly
    @GetMapping("/sync-states")
    public Result syncStates() {
        return Result.success(apiSyncService.listSyncStates());
    }

    @Operation(summary = "查询接口修订历史")
    @PlatformAdminOnly
    @GetMapping("/{id}/revisions")
    public Result revisions(@PathVariable Long id, @RequestParam(defaultValue = "1") long pageNum,
                            @RequestParam(defaultValue = "10") long pageSize) {
        if (apiSyncService.getById(id) == null) throw new NotFoundException("接口不存在");
        return Result.success(apiRevisionService.history(id, pageNum, pageSize));
    }

    @Operation(summary = "查询接口当前定义")
    @PlatformAdminOnly
    @GetMapping("/{id}/definition")
    public Result definition(@PathVariable Long id, @RequestParam(required = false) String apiVersion) {
        return Result.success(apiSyncService.definition(id, apiVersion));
    }

    @Operation(summary = "手动触发接口同步")
    @OperationLog(title = "接口管理", businessType = "OTHER")
    @PlatformAdminOnly
    @PostMapping("/sync")
    public Result sync() {
        int count = apiSyncService.syncApis();
        apiSyncService.refreshApiPolicyCache();
        return Result.success("同步完成，共同步 " + count + " 个接口");
    }

    @Operation(summary = "更新接口信息")
    @OperationLog(title = "接口管理", businessType = "UPDATE")
    @PlatformAdminOnly
    @PutMapping
    public Result update(@RequestBody @Valid ApiUpdateDTO request) {
        // 代码定义由扫描和修订流程维护；权限表单只修改访问策略和启停状态。
        Api api = new Api();
        api.setId(request.getId());
        api.setPermType(request.getPermType());
        api.setStatus(request.getStatus());
        api.setVersion(request.getVersion());
        if (apiService.getById(api.getId()) == null) {
            throw new NotFoundException("接口不存在: " + api.getId());
        }

        boolean success = apiService.updateById(api);
        if (!success) throw new ServiceException(Constants.CODE_409, "接口已更新，请刷新后重新设置权限");
        if (success) {
            try {
                apiSyncService.refreshApiPolicyCache();
            } catch (Exception e) {
                log.error("接口策略已写入数据库，但共享缓存刷新失败", e);
                throw new ServiceException(Constants.CODE_503, "接口策略缓存暂不可用，请稍后重试");
            }
        }
        return Result.success(success);
    }

    @Operation(summary = "查询菜单关联的接口")
    @GetMapping("/menuApi/{menuId}")
    public Result findApisByMenuId(@PathVariable Long menuId) {
        return Result.success(apiService.findApisByMenuId(menuId).stream().map(this::toApiDTO).toList());
    }

    @Operation(summary = "绑定接口到菜单")
    @OperationLog(title = "接口管理", businessType = "UPDATE")
    @PlatformAdminOnly
    @PostMapping("/bindMenu")
    public Result bindMenu(@RequestBody Map<String, Object> params) {
        Long menuId = requireMenuId(params);
        List<Long> apiIds = requireApiIds(params);
        apiService.bindMenu(menuId, apiIds);
        refreshApiPolicyCache();
        return Result.success();
    }

    @Operation(summary = "解绑接口和菜单")
    @OperationLog(title = "接口管理", businessType = "UPDATE")
    @PlatformAdminOnly
    @DeleteMapping("/unbindMenu")
    public Result unbindMenu(@RequestBody Map<String, Object> params) {
        Long menuId = requireMenuId(params);
        List<Long> apiIds = requireApiIds(params);
        apiService.unbindMenu(menuId, apiIds);
        refreshApiPolicyCache();
        return Result.success();
    }

    /**
     * 解析菜单 ID。缺参或格式错误按客户端错误处理，不能落到 500。
     */
    private Long requireMenuId(Map<String, Object> params) {
        Object raw = params == null ? null : params.get("menuId");
        if (raw == null || raw.toString().isBlank()) {
            throw new ServiceException(Constants.CODE_400, "menuId 不能为空");
        }
        try {
            return Long.parseLong(raw.toString().trim());
        } catch (NumberFormatException e) {
            throw new ServiceException(Constants.CODE_400, "menuId 必须是数字");
        }
    }

    /**
     * 解析接口 ID 列表。缺参、空列表或元素非数字都按客户端错误处理。
     */
    private List<Long> requireApiIds(Map<String, Object> params) {
        Object raw = params == null ? null : params.get("apiIds");
        if (!(raw instanceof Collection<?> collection) || collection.isEmpty()) {
            throw new ServiceException(Constants.CODE_400, "apiIds 不能为空");
        }
        List<Long> apiIds = new java.util.ArrayList<>(collection.size());
        for (Object item : collection) {
            if (item instanceof Number number) {
                apiIds.add(number.longValue());
                continue;
            }
            if (item != null) {
                try {
                    apiIds.add(Long.parseLong(item.toString().trim()));
                    continue;
                } catch (NumberFormatException ignored) {
                    // 落到下面统一报参数错误。
                }
            }
            throw new ServiceException(Constants.CODE_400, "apiIds 必须是数字列表");
        }
        return apiIds;
    }
    private void refreshApiPolicyCache() {
        try {
            apiSyncService.refreshApiPolicyCache();
        } catch (Exception e) {
            log.error("接口菜单关系已更新，但共享策略缓存刷新失败", e);
            throw new ServiceException(Constants.CODE_503, "接口策略缓存暂不可用，请稍后重试");
        }
    }

    private Page<ApiDTO> toApiDtoPage(Page<Api> page) {
        Page<ApiDTO> dtoPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        dtoPage.setRecords(page.getRecords().stream().map(this::toApiDTO).toList());
        return dtoPage;
    }

    private ApiDTO toApiDTO(Api api) {
        return BeanConvert.to(Api.class, ApiDTO.class, api);
    }
}
