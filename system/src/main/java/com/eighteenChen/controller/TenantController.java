package com.eighteenChen.controller;

import com.eighteenChen.UserEntity.dto.TenantSaveDTO;
import com.eighteenChen.UserEntity.dto.TenantStatusDTO;
import com.eighteenChen.UserEntity.query.TenantQueryVO;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.service.ITenantService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "租户管理")
@RestController
@RequestMapping("/tenant")
public class TenantController {

    private final ITenantService tenantService;
    private final TenantProperties tenantProperties;

    public TenantController(ITenantService tenantService, TenantProperties tenantProperties) {
        this.tenantService = tenantService;
        this.tenantProperties = tenantProperties;
    }

    @Operation(summary = "分页查询租户")
    @GetMapping("/page")
    public Result page(@Valid TenantQueryVO query) {
        requireTenancyEnabled();
        return Result.success(tenantService.pageTenant(query));
    }

    @Operation(summary = "新增租户")
    @OperationLog(title = "租户管理", businessType = "INSERT")
    @PostMapping
    public Result add(@RequestBody @Valid TenantSaveDTO request) {
        requireTenancyEnabled();
        return Result.success(tenantService.addTenant(request));
    }

    @Operation(summary = "修改租户")
    @OperationLog(title = "租户管理", businessType = "UPDATE")
    @PutMapping
    public Result update(@RequestBody @Valid TenantSaveDTO request) {
        requireTenancyEnabled();
        return Result.success(tenantService.updateTenant(request));
    }

    @Operation(summary = "启停租户")
    @OperationLog(title = "租户管理", businessType = "UPDATE")
    @PutMapping("/status")
    public Result updateStatus(@RequestBody @Valid TenantStatusDTO request) {
        requireTenancyEnabled();
        return Result.success(tenantService.updateStatus(request));
    }

    private void requireTenancyEnabled() {
        if (!tenantProperties.isEnabled()) {
            throw new ForbiddenException("当前未启用租户管理");
        }
    }
}
