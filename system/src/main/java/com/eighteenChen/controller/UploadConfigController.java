package com.eighteenChen.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import com.eighteenChen.ManagementEntity.UploadConfig;
import com.eighteenChen.ManagementEntity.dto.UploadConfigSaveDTO;
import com.eighteenChen.ManagementEntity.query.UploadConfigQueryVO;
import com.eighteenChen.ManagementEntity.vo.UploadConfigVO;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.IUploadConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;

/**
 * 上传配置管理控制器
 */
@Tag(name = "上传配置管理")
@RestController
@RequestMapping("/upload/config")
public class UploadConfigController {

    @Resource
    private IUploadConfigService uploadConfigService;

    @Operation(summary = "新增或修改上传配置")
    @OperationLog(title = "上传配置管理", businessType = "UPDATE", saveParam = false)
    @PlatformAdminOnly
    @PostMapping
    public Result save(@RequestBody @Valid UploadConfigSaveDTO request) {
        // 返回完整实体，前端新增后可直接拿到主键继续做设默认/编辑等操作。
        return Result.success(toResponse(uploadConfigService.saveOrUpdateConfig(request)));
    }

    @Operation(summary = "设置默认上传配置")
    @OperationLog(title = "上传配置管理", businessType = "UPDATE")
    @PlatformAdminOnly
    @PostMapping("/{id}/default")
    public Result setDefault(@PathVariable Long id) {
        uploadConfigService.setDefaultConfig(id);
        return Result.success();
    }

    @Operation(summary = "删除上传配置")
    @OperationLog(title = "上传配置管理", businessType = "DELETE")
    @PlatformAdminOnly
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        return Result.success(uploadConfigService.removeById(id));
    }

    @Operation(summary = "查询所有上传配置")
    @GetMapping
    public Result findAll() {
        return Result.success(uploadConfigService.list().stream().map(this::toResponse).toList());
    }

    @Operation(summary = "查询上传配置详情")
    @GetMapping("/{id}")
    public Result findOne(@PathVariable Long id) {
        return Result.success(toResponse(uploadConfigService.getById(id)));
    }

    /**
     * 获取默认上传配置
     */
    @Operation(summary = "获取默认上传配置")
    @GetMapping("/default")
    public Result getDefault() {
        return Result.success(toResponse(uploadConfigService.getDefaultConfig()));
    }

    @Operation(summary = "分页查询上传配置")
    @GetMapping("/page")
    public Result findPage(@Valid UploadConfigQueryVO query) {
        LambdaQueryWrapperX<UploadConfig> queryWrapper = new LambdaQueryWrapperX<UploadConfig>()
                .likeIfPresent(UploadConfig::getName, query.getName())
                .orderByDesc(UploadConfig::getId);
        Page<UploadConfig> page = uploadConfigService.page(new Page<>(query.getPageNum(), query.getPageSize()), queryWrapper);
        Page<UploadConfigVO> responsePage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        responsePage.setRecords(page.getRecords().stream().map(this::toResponse).toList());
        return Result.success(responsePage);
    }

    private UploadConfigVO toResponse(UploadConfig config) {
        if (config == null) {
            return null;
        }
        UploadConfigVO response = new UploadConfigVO();
        response.setId(config.getId());
        response.setName(config.getName());
        response.setStorageType(config.getStorageType());
        response.setIsDefault(config.getIsDefault());
        response.setStatus(config.getStatus());
        response.setDomain(config.getDomain());
        response.setBucket(config.getBucket());
        response.setEndpoint(config.getEndpoint());
        response.setBasePath(config.getBasePath());
        response.setLocalPath(config.getLocalPath());
        response.setMaxSize(config.getMaxSize());
        response.setAllowedTypes(config.getAllowedTypes());
        response.setRemark(config.getRemark());
        response.setVersion(config.getVersion());
        response.setAccessKeyConfigured(config.getAccessKey() != null && !config.getAccessKey().isBlank());
        response.setSecretKeyConfigured(config.getSecretKey() != null && !config.getSecretKey().isBlank());
        return response;
    }
}
