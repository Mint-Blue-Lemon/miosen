package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.MessagingEntity.UserNotification;
import com.eighteenChen.mapper.UserNotificationMapper;
import com.eighteenChen.service.IUserNotificationService;
import org.springframework.stereotype.Service;

import java.util.Date;

@Service
public class UserNotificationServiceImpl extends ServiceImpl<UserNotificationMapper, UserNotification> implements IUserNotificationService {

    @Override
    public Page<UserNotification> findUserNotifications(Long userId, Integer isRead, int pageNum, int pageSize) {
        return baseMapper.pageByUserAndReadStatus(userId, isRead, pageNum, pageSize);
    }

    @Override
    public UserNotification findByDeliveryId(Long deliveryId) {
        return baseMapper.selectByDeliveryId(deliveryId);
    }

    @Override
    public boolean markAsRead(Long id, Long userId) {
        return baseMapper.markAsReadByIdAndUserId(id, userId) > 0;
    }

    @Override
    public boolean markAllAsRead(Long userId) {
        return baseMapper.markAllReadByUserId(userId) > 0;
    }

    @Override
    public long getUnreadCount(Long userId) {
        return baseMapper.countUnreadByUserId(userId);
    }
}
