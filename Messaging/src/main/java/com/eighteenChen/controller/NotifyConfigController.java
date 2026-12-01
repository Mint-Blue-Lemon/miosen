package com.eighteenChen.controller;

import com.eighteenChen.MessagingEntity.dto.NotifyConfigSaveDTO;
import com.eighteenChen.MessagingEntity.query.NotifyConfigQueryVO;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.common.exception.NotFoundException;
import com.eighteenChen.service.INotifyConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;

@PlatformAdminOnly
@RestController
@RequestMapping("notify/config")
@Slf4j
public class NotifyConfigController {

    @Resource
    private INotifyConfigService notifyConfigService;

    @OperationLog(title = "通知配置", businessType = "UPDATE")
    @PostMapping
    public Result saveOrUpdate(@RequestBody @Valid NotifyConfigSaveDTO request) {
        notifyConfigService.saveOrUpdateConfig(request);
        return Result.success();
    }

    @OperationLog(title = "通知配置", businessType = "DELETE")
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        if (notifyConfigService.getById(id) == null) {
            throw new NotFoundException("通知配置不存在: " + id);
        }
        notifyConfigService.removeById(id);
        return Result.success();
    }

    @GetMapping("/{id}")
    public Result getById(@PathVariable Long id) {
        return Result.success(notifyConfigService.getById(id));
    }

    @GetMapping("/code/{code}")
    public Result getByCode(@PathVariable String code) {
        return Result.success(notifyConfigService.findByCode(code));
    }

    @GetMapping("/list")
    public Result list(@RequestParam(required = false) String bizType) {
        return Result.success(notifyConfigService.listByBizType(bizType));
    }

    @GetMapping("/page")
    public Result page(@Valid NotifyConfigQueryVO query) {
        return Result.success(notifyConfigService.pageConfig(query));
    }
}
