package com.eighteenChen.controller;

import com.eighteenChen.AuthEntity.dto.SocialProviderSaveDTO;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.ISocialProviderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "第三方登录Provider管理")
@RestController
@RequestMapping("/social-provider")
public class SocialProviderController {

    @Resource
    private ISocialProviderService socialProviderService;

    @Operation(summary = "查询Provider列表")
    @GetMapping
    public Result list() {
        return Result.success(socialProviderService.listAll());
    }

    @Operation(summary = "新增或修改Provider")
    @OperationLog(title = "第三方登录Provider", businessType = "UPDATE", saveParam = false)
    @PostMapping
    public Result save(@RequestBody @Valid SocialProviderSaveDTO request) {
        return Result.success(socialProviderService.saveOrUpdateProvider(request));
    }

    @Operation(summary = "启停Provider")
    @OperationLog(title = "第三方登录Provider", businessType = "UPDATE")
    @PostMapping("/status/{id}")
    public Result toggleStatus(@PathVariable Long id, @RequestParam Integer status) {
        socialProviderService.toggleStatus(id, status);
        return Result.success();
    }
}
