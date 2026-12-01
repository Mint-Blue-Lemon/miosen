package com.eighteenChen.service;

import com.eighteenChen.MessagingEntity.NotifyDelivery;
import com.eighteenChen.MessagingEntity.UserNotification;
import com.eighteenChen.service.channel.ChannelDispatcher;
import com.eighteenChen.service.channel.ChannelMessage;
import com.eighteenChen.service.channel.ChannelSendResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Date;

@Component
@Slf4j
public class NotifyDeliveryProcessor {

    private final INotifyDeliveryService deliveryService;
    private final ChannelDispatcher channelDispatcher;
    private final IUserNotificationService userNotificationService;

    public NotifyDeliveryProcessor(INotifyDeliveryService deliveryService,
                                   ChannelDispatcher channelDispatcher,
                                   IUserNotificationService userNotificationService) {
        this.deliveryService = deliveryService;
        this.channelDispatcher = channelDispatcher;
        this.userNotificationService = userNotificationService;
    }

    public boolean deliver(Long deliveryId) {
        NotifyDelivery delivery = deliveryService.claim(deliveryId);
        if (delivery == null) {
            NotifyDelivery current = deliveryService.getById(deliveryId);
            return current != null && "SUCCESS".equals(current.getStatus());
        }

        ChannelSendResult result = channelDispatcher.dispatch(new ChannelMessage(
                delivery.getId(), delivery.getChannelAccountId(), delivery.getConfigCode(), delivery.getChannel(),
                delivery.getRecipient(), delivery.getTitle(), delivery.getContent(),
                delivery.getProviderTemplateCode(), delivery.getProviderSignName(),
                delivery.getProviderParams()));

        if (result.success() && "site".equals(delivery.getChannel())) {
            result = persistSiteNotification(delivery);
        }

        if (result.success()) {
            deliveryService.markSuccess(deliveryId, result);
            return true;
        }
        deliveryService.markFailure(deliveryId, result);
        return false;
    }

    private ChannelSendResult persistSiteNotification(NotifyDelivery delivery) {
        if (delivery.getUserId() == null) {
            return ChannelSendResult.failure("SITE_USER_REQUIRED", "Site notification requires userId");
        }
        UserNotification existing = userNotificationService.findByDeliveryId(delivery.getId());
        if (existing != null) {
            return ChannelSendResult.ok();
        }

        UserNotification notification = new UserNotification();
        notification.setDeliveryId(delivery.getId());
        notification.setChannelTemplateId(delivery.getChannelTemplateId());
        notification.setTemplateParams(delivery.getTemplateParams());
        notification.setUserId(delivery.getUserId());
        notification.setTemplateCode(delivery.getConfigCode());
        notification.setConfigCode(delivery.getConfigCode());
        notification.setTitle(delivery.getTitle());
        notification.setContent(delivery.getContent());
        notification.setType(2);
        notification.setChannel("site");
        notification.setBizType(delivery.getBizType());
        notification.setIsRead(0);
        notification.setLinkType("none");
        notification.setIsDeleted(0);
        notification.setCreateTime(new Date());
        try {
            return userNotificationService.save(notification)
                    ? ChannelSendResult.ok()
                    : ChannelSendResult.failure(
                            "SITE_NOTIFICATION_PERSIST_FAILED", "User notification insert returned false");
        } catch (Exception e) {
            UserNotification duplicate = userNotificationService.findByDeliveryId(delivery.getId());
            if (duplicate != null) {
                return ChannelSendResult.ok();
            }
            log.error("Site notification persistence failed: deliveryId={}", delivery.getId(), e);
            return ChannelSendResult.failure("SITE_NOTIFICATION_PERSIST_EXCEPTION", e.getMessage());
        }
    }
}
