package com.eighteenChen.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.MessagingEntity.NotifyDelivery;
import com.eighteenChen.MessagingEntity.enums.NotifyDeliveryStatus;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import org.apache.ibatis.annotations.Mapper;

import java.util.Date;
import java.util.List;

@Mapper
public interface NotifyDeliveryMapper extends BaseMapperX<NotifyDelivery> {

    default NotifyDelivery selectByBusinessKeyAndChannel(String businessKey, String channel) {
        return selectOne(new LambdaQueryWrapper<NotifyDelivery>()
                .eq(NotifyDelivery::getBusinessKey, businessKey)
                .eq(NotifyDelivery::getChannel, channel)
                .eq(NotifyDelivery::getIsDeleted, 0)
                .last("LIMIT 1"));
    }

    default List<NotifyDelivery> selectRetryable(Date now, int batchSize) {
        return selectList(new LambdaQueryWrapper<NotifyDelivery>()
                .eq(NotifyDelivery::getIsDeleted, 0)
                .and(status -> status
                        .eq(NotifyDelivery::getStatus, NotifyDeliveryStatus.PENDING)
                        .or(retry -> retry
                                .eq(NotifyDelivery::getStatus, NotifyDeliveryStatus.RETRY_WAIT)
                                .le(NotifyDelivery::getNextRetryTime, now)))
                .orderByAsc(NotifyDelivery::getCreateTime)
                .last("LIMIT " + Math.max(1, batchSize)));
    }

    default List<NotifyDelivery> selectStaleProcessing(Date staleBefore, int batchSize) {
        return selectList(new LambdaQueryWrapper<NotifyDelivery>()
                .select(NotifyDelivery::getId)
                .eq(NotifyDelivery::getIsDeleted, 0)
                .eq(NotifyDelivery::getStatus, NotifyDeliveryStatus.PROCESSING)
                .le(NotifyDelivery::getUpdateTime, staleBefore)
                .orderByAsc(NotifyDelivery::getUpdateTime)
                .last("LIMIT " + Math.max(1, batchSize)));
    }

    default Page<NotifyDelivery> selectDeliveryPage(String configCode, String channel, String status,
                                                     Long userId, int pageNum, int pageSize) {
        LambdaQueryWrapper<NotifyDelivery> wrapper = new LambdaQueryWrapper<NotifyDelivery>()
                .eq(NotifyDelivery::getIsDeleted, 0)
                .orderByDesc(NotifyDelivery::getCreateTime);
        if (configCode != null && !configCode.isBlank()) {
            wrapper.eq(NotifyDelivery::getConfigCode, configCode);
        }
        if (channel != null && !channel.isBlank()) {
            wrapper.eq(NotifyDelivery::getChannel, channel);
        }
        if (status != null && !status.isBlank()) {
            wrapper.eq(NotifyDelivery::getStatus, status);
        }
        if (userId != null) {
            wrapper.eq(NotifyDelivery::getUserId, userId);
        }
        return selectPage(new Page<>(pageNum, pageSize), wrapper);
    }
}
