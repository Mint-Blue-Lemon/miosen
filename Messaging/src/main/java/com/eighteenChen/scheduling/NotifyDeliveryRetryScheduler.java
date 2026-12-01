package com.eighteenChen.scheduling;

import com.eighteenChen.MessagingEntity.NotifyDelivery;
import com.eighteenChen.service.INotifyDeliveryService;
import com.eighteenChen.service.NotifyDeliveryProcessor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class NotifyDeliveryRetryScheduler {

    private final INotifyDeliveryService deliveryService;
    private final NotifyDeliveryProcessor deliveryProcessor;

    @Value("${miosen.messaging.delivery.retry-batch-size:50}")
    private int batchSize;

    @Value("${miosen.messaging.delivery.processing-timeout-ms:600000}")
    private long processingTimeoutMs;

    public NotifyDeliveryRetryScheduler(INotifyDeliveryService deliveryService,
                                        NotifyDeliveryProcessor deliveryProcessor) {
        this.deliveryService = deliveryService;
        this.deliveryProcessor = deliveryProcessor;
    }

    @Scheduled(
            fixedDelayString = "${miosen.messaging.delivery.retry-interval-ms:30000}",
            initialDelayString = "${miosen.messaging.delivery.retry-initial-delay-ms:30000}")
    public void retryDueDeliveries() {
        deliveryService.recoverStaleProcessing(
                new java.util.Date(System.currentTimeMillis() - Math.max(1000, processingTimeoutMs)), batchSize);
        for (NotifyDelivery delivery : deliveryService.findRetryable(batchSize)) {
            try {
                deliveryProcessor.deliver(delivery.getId());
            } catch (Exception e) {
                log.error("Notification retry failed unexpectedly: deliveryId={}", delivery.getId(), e);
            }
        }
    }
}
