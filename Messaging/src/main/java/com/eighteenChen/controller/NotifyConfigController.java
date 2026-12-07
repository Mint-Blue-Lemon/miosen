package com.eighteenChen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.eighteenChen.MessagingEntity.dto.NotifyConfigSaveDTO;
import com.eighteenChen.MessagingEntity.query.NotifyConfigQueryVO;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.common.exception.NotFoundException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.service.INotifyConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;

@PlatformAdminOnly
@RestController
@RequestMapping("notify/config")
@Slf4j
@Tag(name = "通知配置")
public class NotifyConfigController {

    @Resource
    private INotifyConfigService notifyConfigService;

    @OperationLog(title = "通知配置", businessType = "UPDATE")
    @Operation(summary = "新增或修改通知配置")
    @PostMapping
    public Result saveOrUpdate(@RequestBody @Valid NotifyConfigSaveDTO request) {
        if (!notifyConfigService.saveOrUpdateConfig(request)) {
            throw new ValidationException("通知配置已被修改，请刷新后重试");
        }
        return Result.success();
    }

    @OperationLog(title = "通知配置", businessType = "DELETE")
    @Operation(summary = "删除通知配置")
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        if (!notifyConfigService.deleteConfig(id)) {
            throw new NotFoundException("通知配置不存在: " + id);
        }
        return Result.success();
    }

    @Operation(summary = "查询通知配置详情")
    @GetMapping("/{id}")
    public Result getById(@PathVariable Long id) {
        return Result.success(notifyConfigService.getById(id));
    }

    @Operation(summary = "按编码查询通知配置")
    @GetMapping("/code/{code}")
    public Result getByCode(@PathVariable String code) {
        return Result.success(notifyConfigService.findByCode(code));
    }

    @Operation(summary = "查询通知配置列表")
    @GetMapping("/list")
    public Result list(@RequestParam(required = false) String bizType) {
        return Result.success(notifyConfigService.listByBizType(bizType));
    }

    @Operation(summary = "分页查询通知配置")
    @GetMapping("/page")
    public Result page(@Valid NotifyConfigQueryVO query) {
        return Result.success(notifyConfigService.pageConfig(query));
    }
}
