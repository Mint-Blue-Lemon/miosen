package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.MessagingEntity.UserNotification;

public interface IUserNotificationService extends IService<UserNotification> {

    Page<UserNotification> findUserNotifications(Long userId, Integer isRead, int pageNum, int pageSize);

    boolean markAsRead(Long id, Long userId);

    boolean markAllAsRead(Long userId);

    long getUnreadCount(Long userId);

    UserNotification findByDeliveryId(Long deliveryId);
}
