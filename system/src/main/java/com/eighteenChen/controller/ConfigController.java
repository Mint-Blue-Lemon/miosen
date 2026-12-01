package com.eighteenChen.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.ManagementEntity.Config;
import com.eighteenChen.ManagementEntity.dto.ConfigSaveDTO;
import com.eighteenChen.ManagementEntity.query.ConfigQueryVO;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.IConfigService;
import com.eighteenChen.service.PublicSiteConfigService;
import com.eighteenChen.framework.security.annotation.PublicApi;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;

/**
 * 系统配置管理控制器
 */
@Tag(name = "参数管理")
@RestController
@RequestMapping("/config")
public class ConfigController {

    @Resource
    private IConfigService configService;

    @Resource
    private PublicSiteConfigService publicSiteConfigService;

    @Operation(summary = "读取网站公开页尾")
    @PublicApi("网站备案、公司和联系方式公开展示，仅返回固定白名单字段")
    @GetMapping("/public-site")
    public Result publicSite() {
        return Result.success(publicSiteConfigService.getFooter());
    }

    @Operation(summary = "新增或修改配置")
    @OperationLog(title = "参数管理", businessType = "UPDATE")
    @PlatformAdminOnly
    @PostMapping
    public Result save(@RequestBody @Valid ConfigSaveDTO request) {
        return Result.success(configService.saveOrUpdateConfig(request));
    }

    @Operation(summary = "删除配置")
    @OperationLog(title = "参数管理", businessType = "DELETE")
    @PlatformAdminOnly
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        return Result.success(configService.removeConfig(id));
    }

    @Operation(summary = "查询所有配置")
    @GetMapping
    public Result findAll() {
        return Result.success(configService.list());
    }

    @Operation(summary = "查询配置详情")
    @GetMapping("/{id}")
    public Result findOne(@PathVariable Long id) {
        return Result.success(configService.getById(id));
    }

    /**
     * 根据key获取配置值
     */
    @Operation(summary = "根据key获取配置值")
    @GetMapping("/key/{key}")
    public Result getValueByKey(@PathVariable String key) {
        return Result.success((Object) configService.getValueByKey(key));
    }

    @Operation(summary = "刷新系统配置缓存")
    @OperationLog(title = "参数管理", businessType = "UPDATE")
    @PlatformAdminOnly
    @PostMapping("/cache/refresh")
    public Result refreshCache() {
        configService.refreshCache();
        return Result.success();
    }

    @Operation(summary = "分页查询配置")
    @GetMapping("/page")
    public Result findPage(@Valid ConfigQueryVO query) {
        return Result.success(configService.pageConfig(query));
    }
}
