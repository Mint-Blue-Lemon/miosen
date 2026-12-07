package com.eighteenChen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.eighteenChen.MessagingEntity.NotifyChannelTemplate;
import com.eighteenChen.MessagingEntity.dto.NotifyChannelTemplateSaveDTO;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.common.exception.NotFoundException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.service.INotifyChannelTemplateService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.util.List;

@PlatformAdminOnly
@RestController
@RequestMapping("notify/channel-template")
@Slf4j
@Tag(name = "通知渠道模板")
public class NotifyChannelTemplateController {

    @Resource
    private INotifyChannelTemplateService channelTemplateService;

    @OperationLog(title = "通知渠道模板", businessType = "UPDATE")
    @Operation(summary = "新增或修改通知渠道模板")
    @PostMapping
    public Result saveOrUpdate(@RequestBody @Valid NotifyChannelTemplateSaveDTO request) {
        if (!channelTemplateService.saveTemplate(request)) {
            throw new ValidationException("渠道模板已被修改，请刷新后重试");
        }
        return Result.success();
    }

    @OperationLog(title = "通知渠道模板", businessType = "DELETE")
    @Operation(summary = "删除通知渠道模板")
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        if (channelTemplateService.getById(id) == null) {
            throw new NotFoundException("渠道模板不存在: " + id);
        }
        channelTemplateService.removeById(id);
        return Result.success();
    }

    @Operation(summary = "查询通知配置的渠道模板")
    @GetMapping("/config/{configId}")
    public Result listByConfigId(@PathVariable Long configId) {
        List<NotifyChannelTemplate> list = channelTemplateService.findByConfigId(configId);
        return Result.success(list);
    }

    @Operation(summary = "查询指定渠道通知模板")
    @GetMapping("/config/{configId}/channel/{channel}")
    public Result getByConfigIdAndChannel(@PathVariable Long configId, @PathVariable String channel) {
        return Result.success(channelTemplateService.findByConfigIdAndChannel(configId, channel));
    }
}
