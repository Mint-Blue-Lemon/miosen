package com.eighteenChen.controller;

import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.MessagingEntity.NotifyConfigVar;
import com.eighteenChen.MessagingEntity.dto.NotifyConfigVarSaveDTO;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.common.exception.NotFoundException;
import com.eighteenChen.service.INotifyConfigVarService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.util.List;

@PlatformAdminOnly
@RestController
@RequestMapping("notify/config-var")
@Slf4j
public class NotifyConfigVarController {

    @Resource
    private INotifyConfigVarService configVarService;

    @OperationLog(title = "通知配置变量", businessType = "UPDATE")
    @PostMapping
    public Result saveOrUpdate(@RequestBody @Valid NotifyConfigVarSaveDTO request) {
        NotifyConfigVar configVar = BeanConvert.to(NotifyConfigVarSaveDTO.class, NotifyConfigVar.class, request);
        configVarService.saveOrUpdate(configVar);
        return Result.success();
    }

    @OperationLog(title = "通知配置变量", businessType = "DELETE")
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        if (configVarService.getById(id) == null) {
            throw new NotFoundException("通知配置变量不存在: " + id);
        }
        configVarService.removeById(id);
        return Result.success();
    }

    @GetMapping("/config/{configId}")
    public Result listByConfigId(@PathVariable Long configId) {
        List<NotifyConfigVar> list = configVarService.findByConfigId(configId);
        return Result.success(list);
    }

    @OperationLog(title = "通知配置变量", businessType = "UPDATE")
    @PostMapping("/batch/{configId}")
    public Result batchSave(@PathVariable Long configId, @RequestBody List<NotifyConfigVarSaveDTO> vars) {
        List<NotifyConfigVar> entities = vars.stream().map(item -> {
            NotifyConfigVar var = BeanConvert.to(NotifyConfigVarSaveDTO.class, NotifyConfigVar.class, item);
            var.setConfigId(configId);
            return var;
        }).toList();
        configVarService.saveOrUpdateBatch(entities);
        return Result.success();
    }
}
