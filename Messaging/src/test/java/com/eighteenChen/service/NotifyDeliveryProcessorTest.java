package com.eighteenChen.service;

import com.eighteenChen.MessagingEntity.NotifyDelivery;
import com.eighteenChen.MessagingEntity.UserNotification;
import com.eighteenChen.MessagingEntity.enums.NotifyDeliveryStatus;
import com.eighteenChen.service.channel.ChannelDispatcher;
import com.eighteenChen.service.channel.ChannelSendResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotifyDeliveryProcessorTest {

    @Test
    void shouldMarkSiteDeliveryFailedWhenUserNotificationCannotBePersisted() {
        INotifyDeliveryService deliveryService = mock(INotifyDeliveryService.class);
        ChannelDispatcher dispatcher = mock(ChannelDispatcher.class);
        IUserNotificationService userNotificationService = mock(IUserNotificationService.class);
        NotifyDeliveryProcessor processor = new NotifyDeliveryProcessor(
                deliveryService, dispatcher, userNotificationService);

        NotifyDelivery delivery = new NotifyDelivery();
        delivery.setId(7L);
        delivery.setStatus(NotifyDeliveryStatus.PROCESSING);
        delivery.setChannel("site");
        delivery.setConfigCode("AI_REQUIREMENT_COMPLETED");
        delivery.setUserId(9L);
        delivery.setTitle("Completed");
        delivery.setContent("Done");
        when(deliveryService.claim(7L)).thenReturn(delivery);
        when(dispatcher.dispatch(any())).thenReturn(ChannelSendResult.ok());
        when(userNotificationService.findByDeliveryId(7L)).thenReturn(null);
        when(userNotificationService.save(any(UserNotification.class))).thenReturn(false);

        boolean success = processor.deliver(7L);

        assertFalse(success);
        verify(deliveryService).markFailure(any(Long.class), any(ChannelSendResult.class));
    }
}
