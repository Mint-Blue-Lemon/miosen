package com.eighteenChen.mapper;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.MessagingEntity.UserNotification;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import org.apache.ibatis.annotations.Mapper;

import java.util.Date;

@Mapper
public interface UserNotificationMapper extends BaseMapperX<UserNotification> {

    default Page<UserNotification> pageByUserAndReadStatus(Long userId, Integer isRead, int pageNum, int pageSize) {
        LambdaQueryWrapperX<UserNotification> wrapper = new LambdaQueryWrapperX<UserNotification>()
                .eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getIsDeleted, 0)
                .eqIfPresent(UserNotification::getIsRead, isRead)
                .orderByDesc(UserNotification::getCreateTime);
        return selectPage(new Page<>(pageNum, pageSize), wrapper);
    }

    default long countUnreadByUserId(Long userId) {
        return selectCount(new LambdaQueryWrapperX<UserNotification>()
                .eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getIsRead, 0)
                .eq(UserNotification::getIsDeleted, 0));
    }

    default UserNotification selectByDeliveryId(Long deliveryId) {
        return selectOne(new LambdaQueryWrapperX<UserNotification>()
                .eq(UserNotification::getDeliveryId, deliveryId)
                .eq(UserNotification::getIsDeleted, 0)
                .last("LIMIT 1"));
    }

    default int markAsReadByIdAndUserId(Long id, Long userId) {
        return update(new LambdaUpdateWrapper<UserNotification>()
                .eq(UserNotification::getId, id)
                .eq(UserNotification::getUserId, userId)
                .set(UserNotification::getIsRead, 1)
                .set(UserNotification::getReadTime, new Date()));
    }

    default int markAllReadByUserId(Long userId) {
        return update(new LambdaUpdateWrapper<UserNotification>()
                .eq(UserNotification::getUserId, userId)
                .eq(UserNotification::getIsRead, 0)
                .eq(UserNotification::getIsDeleted, 0)
                .set(UserNotification::getIsRead, 1)
                .set(UserNotification::getReadTime, new Date()));
    }
}
