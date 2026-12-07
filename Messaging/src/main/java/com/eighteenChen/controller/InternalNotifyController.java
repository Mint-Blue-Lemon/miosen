package com.eighteenChen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import cn.hutool.core.util.StrUtil;
import com.eighteenChen.MessagingEntity.dto.NotifyUserRequestDTO;
import com.eighteenChen.framework.common.exception.ServiceException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import com.eighteenChen.service.NotifyService;
import jakarta.validation.Valid;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 企业内部服务触发的用户通知入口（站内信 / 邮件 / 短信）。
 *
 * <p>租户解析规则：开启租户隔离时使用调用方传入的 tenantId；
 * 关闭租户隔离时忽略传入值，统一回落到 {@code miosen.tenant.default-tenant-id}，
 * 避免单租户部署里调用方漏传或传错导致通知投递到错误租户。</p>
 */
@Slf4j
@RestController
@RequestMapping("internal/notify")
@RequiresInternalService
@Tag(name = "内部通知")
public class InternalNotifyController {

    private final NotifyService notifyService;
    private final TenantProperties tenantProperties;

    public InternalNotifyController(NotifyService notifyService, TenantProperties tenantProperties) {
        this.notifyService = notifyService;
        this.tenantProperties = tenantProperties;
    }

    @Operation(summary = "向用户发送内部通知")
    @PostMapping("/user")
    public Result<Map<String, Boolean>> sendToUser(@RequestBody @Valid NotifyUserRequestDTO request) {
        Long tenantId = resolveTenantId(request.getTenantId());
        Map<String, Boolean> results = TenantUtils.withTenantId(tenantId, () -> {
            Map<String, Boolean> channelResults = new LinkedHashMap<>();
            channelResults.put("site", sendSafely(request, "site", null));
            channelResults.put("email", StrUtil.isNotBlank(request.getEmail())
                    && sendSafely(request, "email", request.getEmail()));
            channelResults.put("sms", StrUtil.isNotBlank(request.getPhone())
                    && sendSafely(request, "sms", request.getPhone()));
            return channelResults;
        });
        return Result.success(results);
    }

    private Long resolveTenantId(Long requestedTenantId) {
        if (!tenantProperties.isEnabled()) {
            Long defaultTenantId = tenantProperties.getDefaultTenantId();
            if (defaultTenantId == null || defaultTenantId <= 0) {
                throw new ServiceException(Constants.CODE_400, "非租户模式未配置默认租户");
            }
            return defaultTenantId;
        }
        if (requestedTenantId == null || requestedTenantId <= 0) {
            throw new ServiceException(Constants.CODE_400, "开启租户隔离时必须指定 tenantId");
        }
        return requestedTenantId;
    }

    private boolean sendSafely(NotifyUserRequestDTO request, String channel, String recipient) {
        try {
            return notifyService.send(request.getConfigCode(), channel, request.getUserId(),
                    request.getVariables(), recipient, request.getBusinessKey());
        } catch (Exception e) {
            log.error("Notification channel failed: configCode={}, channel={}, userId={}",
                    request.getConfigCode(), channel, request.getUserId(), e);
            return false;
        }
    }
}
