package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.MessagingEntity.NotifyDelivery;
import com.eighteenChen.service.channel.ChannelSendResult;

import java.util.Date;
import java.util.List;

public interface INotifyDeliveryService extends IService<NotifyDelivery> {

    NotifyDelivery register(NotifyDelivery delivery);

    NotifyDelivery claim(Long deliveryId);

    void markSuccess(Long deliveryId, ChannelSendResult result);

    void markFailure(Long deliveryId, ChannelSendResult result);

    boolean prepareManualRetry(Long deliveryId);

    int recoverStaleProcessing(Date staleBefore, int batchSize);

    List<NotifyDelivery> findRetryable(int batchSize);

    Page<NotifyDelivery> pageDelivery(String configCode, String channel, String status,
                                      Long userId, int pageNum, int pageSize);
}
