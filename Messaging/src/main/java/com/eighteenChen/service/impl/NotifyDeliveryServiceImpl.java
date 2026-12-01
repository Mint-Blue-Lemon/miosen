package com.eighteenChen.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.MessagingEntity.NotifyDelivery;
import com.eighteenChen.MessagingEntity.enums.NotifyDeliveryStatus;
import com.eighteenChen.mapper.NotifyDeliveryMapper;
import com.eighteenChen.service.INotifyDeliveryService;
import com.eighteenChen.service.channel.ChannelSendResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;

import java.util.Date;
import java.util.List;

@Slf4j
@Service
public class NotifyDeliveryServiceImpl extends ServiceImpl<NotifyDeliveryMapper, NotifyDelivery>
        implements INotifyDeliveryService {

    @Value("${miosen.messaging.delivery.initial-retry-delay-ms:30000}")
    private long initialRetryDelayMs;

    @Value("${miosen.messaging.delivery.max-retry-delay-ms:3600000}")
    private long maxRetryDelayMs;

    @Override
    public NotifyDelivery register(NotifyDelivery delivery) {
        if (StrUtil.isNotBlank(delivery.getBusinessKey())) {
            NotifyDelivery existing = baseMapper.selectByBusinessKeyAndChannel(
                    delivery.getBusinessKey(), delivery.getChannel());
            if (existing != null) {
                return existing;
            }
        }
        try {
            save(delivery);
            return delivery;
        } catch (DuplicateKeyException e) {
            if (StrUtil.isBlank(delivery.getBusinessKey())) {
                throw e;
            }
            NotifyDelivery existing = baseMapper.selectByBusinessKeyAndChannel(
                    delivery.getBusinessKey(), delivery.getChannel());
            if (existing == null) {
                throw e;
            }
            return existing;
        }
    }

    @Override
    public NotifyDelivery claim(Long deliveryId) {
        NotifyDelivery current = getById(deliveryId);
        if (current == null || (!NotifyDeliveryStatus.PENDING.equals(current.getStatus())
                && !NotifyDeliveryStatus.RETRY_WAIT.equals(current.getStatus()))) {
            return null;
        }
        int nextAttempt = valueOrDefault(current.getAttemptCount(), 0) + 1;
        int updated = baseMapper.update(null, new LambdaUpdateWrapper<NotifyDelivery>()
                .eq(NotifyDelivery::getId, deliveryId)
                .in(NotifyDelivery::getStatus,
                        NotifyDeliveryStatus.PENDING, NotifyDeliveryStatus.RETRY_WAIT)
                .set(NotifyDelivery::getStatus, NotifyDeliveryStatus.PROCESSING)
                .set(NotifyDelivery::getAttemptCount, nextAttempt)
                .set(NotifyDelivery::getNextRetryTime, null)
                .set(NotifyDelivery::getUpdateTime, new Date()));
        return updated == 0 ? null : getById(deliveryId);
    }

    @Override
    public void markSuccess(Long deliveryId, ChannelSendResult result) {
        baseMapper.update(null, new LambdaUpdateWrapper<NotifyDelivery>()
                .eq(NotifyDelivery::getId, deliveryId)
                .eq(NotifyDelivery::getStatus, NotifyDeliveryStatus.PROCESSING)
                .set(NotifyDelivery::getStatus, NotifyDeliveryStatus.SUCCESS)
                .set(NotifyDelivery::getLastErrorCode, null)
                .set(NotifyDelivery::getLastErrorMessage, null)
                .set(NotifyDelivery::getProviderRequestId, result.providerRequestId())
                .set(NotifyDelivery::getProviderSerialNo, result.providerSerialNo())
                .set(NotifyDelivery::getSentTime, new Date())
                .set(NotifyDelivery::getUpdateTime, new Date()));
    }

    @Override
    public void markFailure(Long deliveryId, ChannelSendResult result) {
        NotifyDelivery current = getById(deliveryId);
        if (current == null || !NotifyDeliveryStatus.PROCESSING.equals(current.getStatus())) {
            return;
        }
        int attempts = valueOrDefault(current.getAttemptCount(), 0);
        int maxAttempts = Math.max(1, valueOrDefault(current.getMaxAttempts(), 3));
        boolean retryable = attempts < maxAttempts;
        Date nextRetryTime = retryable
                ? new Date(System.currentTimeMillis() + retryDelay(attempts))
                : null;
        baseMapper.update(null, new LambdaUpdateWrapper<NotifyDelivery>()
                .eq(NotifyDelivery::getId, deliveryId)
                .eq(NotifyDelivery::getStatus, NotifyDeliveryStatus.PROCESSING)
                .set(NotifyDelivery::getStatus,
                        retryable ? NotifyDeliveryStatus.RETRY_WAIT : NotifyDeliveryStatus.FAILED)
                .set(NotifyDelivery::getNextRetryTime, nextRetryTime)
                .set(NotifyDelivery::getLastErrorCode, truncate(result.code(), 100))
                .set(NotifyDelivery::getLastErrorMessage, truncate(result.message(), 1000))
                .set(NotifyDelivery::getProviderRequestId, result.providerRequestId())
                .set(NotifyDelivery::getProviderSerialNo, result.providerSerialNo())
                .set(NotifyDelivery::getUpdateTime, new Date()));
    }

    @Override
    public boolean prepareManualRetry(Long deliveryId) {
        return baseMapper.update(null, new LambdaUpdateWrapper<NotifyDelivery>()
                .eq(NotifyDelivery::getId, deliveryId)
                .in(NotifyDelivery::getStatus,
                        NotifyDeliveryStatus.FAILED, NotifyDeliveryStatus.RETRY_WAIT)
                .set(NotifyDelivery::getStatus, NotifyDeliveryStatus.PENDING)
                .set(NotifyDelivery::getAttemptCount, 0)
                .set(NotifyDelivery::getNextRetryTime, null)
                .set(NotifyDelivery::getLastErrorCode, null)
                .set(NotifyDelivery::getLastErrorMessage, null)
                .set(NotifyDelivery::getUpdateTime, new Date())) > 0;
    }

    @Override
    public int recoverStaleProcessing(Date staleBefore, int batchSize) {
        int recovered = 0;
        for (NotifyDelivery stale : baseMapper.selectStaleProcessing(staleBefore, batchSize)) {
            int updated = baseMapper.update(null, new LambdaUpdateWrapper<NotifyDelivery>()
                    .eq(NotifyDelivery::getId, stale.getId())
                    .eq(NotifyDelivery::getStatus, NotifyDeliveryStatus.PROCESSING)
                    .le(NotifyDelivery::getUpdateTime, staleBefore)
                    .set(NotifyDelivery::getStatus, NotifyDeliveryStatus.RETRY_WAIT)
                    .set(NotifyDelivery::getNextRetryTime, new Date())
                    .set(NotifyDelivery::getLastErrorCode, "PROCESSING_TIMEOUT")
                    .set(NotifyDelivery::getLastErrorMessage,
                            "Delivery worker stopped before the provider result was persisted")
                    .set(NotifyDelivery::getUpdateTime, new Date()));
            recovered += updated;
        }
        if (recovered > 0) {
            log.warn("Recovered stale notification deliveries: count={}, staleBefore={}", recovered, staleBefore);
        }
        return recovered;
    }

    @Override
    public List<NotifyDelivery> findRetryable(int batchSize) {
        return baseMapper.selectRetryable(new Date(), batchSize);
    }

    @Override
    public Page<NotifyDelivery> pageDelivery(String configCode, String channel, String status,
                                             Long userId, int pageNum, int pageSize) {
        return baseMapper.selectDeliveryPage(configCode, channel, status, userId, pageNum, pageSize);
    }

    private long retryDelay(int attempt) {
        int exponent = Math.max(0, Math.min(attempt - 1, 20));
        long multiplier = 1L << exponent;
        if (initialRetryDelayMs > Long.MAX_VALUE / multiplier) {
            return maxRetryDelayMs;
        }
        return Math.min(maxRetryDelayMs, initialRetryDelayMs * multiplier);
    }

    private int valueOrDefault(Integer value, int defaultValue) {
        return value == null ? defaultValue : value;
    }

    private String truncate(String value, int maxLength) {
        return value == null || value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
