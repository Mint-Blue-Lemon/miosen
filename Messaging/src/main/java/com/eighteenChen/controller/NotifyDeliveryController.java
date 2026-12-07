package com.eighteenChen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.MessagingEntity.NotifyDelivery;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.INotifyDeliveryService;
import com.eighteenChen.service.NotifyDeliveryProcessor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 平台级通知投递维护。
 */
@PlatformAdminOnly
@RestController
@RequestMapping("notify/delivery")
@Tag(name = "通知投递")
public class NotifyDeliveryController {

    private final INotifyDeliveryService deliveryService;
    private final NotifyDeliveryProcessor deliveryProcessor;

    public NotifyDeliveryController(INotifyDeliveryService deliveryService,
                                    NotifyDeliveryProcessor deliveryProcessor) {
        this.deliveryService = deliveryService;
        this.deliveryProcessor = deliveryProcessor;
    }

    @Operation(summary = "分页查询通知投递记录")
    @GetMapping("/page")
    public Result<?> page(@RequestParam(required = false) String configCode,
                          @RequestParam(required = false) String channel,
                          @RequestParam(required = false) String status,
                          @RequestParam(required = false) Long userId,
                          @RequestParam(defaultValue = "1") int pageNum,
                          @RequestParam(defaultValue = "20") int pageSize) {
        Page<NotifyDelivery> page = deliveryService.pageDelivery(
                configCode, channel, status, userId, pageNum, Math.min(Math.max(pageSize, 1), 200));
        return Result.success(page.convert(this::toView));
    }

    @Operation(summary = "查询通知投递详情")
    @GetMapping("/{id}")
    public Result<?> get(@PathVariable Long id) {
        NotifyDelivery delivery = deliveryService.getById(id);
        return delivery == null ? Result.error(Constants.CODE_602, "投递记录不存在") : Result.success(toView(delivery));
    }

    @OperationLog(title = "通知投递", businessType = "UPDATE")
    @Operation(summary = "重试通知投递")
    @PostMapping("/{id}/retry")
    public Result<?> retry(@PathVariable Long id) {
        if (!deliveryService.prepareManualRetry(id)) {
            return Result.error(Constants.CODE_603, "当前投递状态不允许重试");
        }
        boolean success = deliveryProcessor.deliver(id);
        return Result.success(Map.of("success", success));
    }

    private Map<String, Object> toView(NotifyDelivery delivery) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", delivery.getId());
        view.put("requestId", delivery.getRequestId());
        view.put("businessKey", delivery.getBusinessKey());
        view.put("tenantId", delivery.getTenantId());
        view.put("userId", delivery.getUserId());
        view.put("configCode", delivery.getConfigCode());
        view.put("bizType", delivery.getBizType());
        view.put("channel", delivery.getChannel());
        view.put("recipient", maskRecipient(delivery.getRecipient()));
        view.put("title", delivery.getTitle());
        view.put("content", delivery.getContent());
        view.put("status", delivery.getStatus());
        view.put("attemptCount", delivery.getAttemptCount());
        view.put("maxAttempts", delivery.getMaxAttempts());
        view.put("nextRetryTime", delivery.getNextRetryTime());
        view.put("lastErrorCode", delivery.getLastErrorCode());
        view.put("lastErrorMessage", delivery.getLastErrorMessage());
        view.put("providerRequestId", delivery.getProviderRequestId());
        view.put("providerSerialNo", delivery.getProviderSerialNo());
        view.put("sentTime", delivery.getSentTime());
        view.put("createTime", delivery.getCreateTime());
        return view;
    }

    private String maskRecipient(String recipient) {
        if (recipient == null || recipient.isBlank()) {
            return recipient;
        }

        int at = recipient.indexOf('@');
        if (at > 1) {
            return recipient.substring(0, 1) + "***" + recipient.substring(at);
        }
        if (recipient.length() >= 7) {
            return recipient.substring(0, 3) + "****" + recipient.substring(recipient.length() - 4);
        }
        return "***";
    }
}
