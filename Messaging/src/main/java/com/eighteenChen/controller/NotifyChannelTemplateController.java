package com.eighteenChen.controller;

import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.MessagingEntity.NotifyChannelTemplate;
import com.eighteenChen.MessagingEntity.dto.NotifyChannelTemplateSaveDTO;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.common.exception.NotFoundException;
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
public class NotifyChannelTemplateController {

    @Resource
    private INotifyChannelTemplateService channelTemplateService;

    @OperationLog(title = "通知渠道模板", businessType = "UPDATE")
    @PostMapping
    public Result saveOrUpdate(@RequestBody @Valid NotifyChannelTemplateSaveDTO request) {
        NotifyChannelTemplate template = BeanConvert.to(NotifyChannelTemplateSaveDTO.class, NotifyChannelTemplate.class, request);
        channelTemplateService.saveOrUpdate(template);
        return Result.success();
    }

    @OperationLog(title = "通知渠道模板", businessType = "DELETE")
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        if (channelTemplateService.getById(id) == null) {
            throw new NotFoundException("渠道模板不存在: " + id);
        }
        channelTemplateService.removeById(id);
        return Result.success();
    }

    @GetMapping("/config/{configId}")
    public Result listByConfigId(@PathVariable Long configId) {
        List<NotifyChannelTemplate> list = channelTemplateService.findByConfigId(configId);
        return Result.success(list);
    }

    @GetMapping("/config/{configId}/channel/{channel}")
    public Result getByConfigIdAndChannel(@PathVariable Long configId, @PathVariable String channel) {
        return Result.success(channelTemplateService.findByConfigIdAndChannel(configId, channel));
    }
}
