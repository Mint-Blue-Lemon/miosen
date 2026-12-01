package com.eighteenChen.controller;

import com.eighteenChen.MessagingEntity.dto.NotifyUserRequestDTO;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.service.NotifyService;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class InternalNotifyControllerTest {

    @Test
    void shouldDispatchAllConfiguredUserChannelsIndependently() {
        NotifyService notifyService = mock(NotifyService.class);
        InternalNotifyController controller = new InternalNotifyController(notifyService, new TenantProperties());
        NotifyUserRequestDTO request = request();
        request.setEmail("customer@example.com");
        request.setPhone("13800138000");
        when(notifyService.send(request.getConfigCode(), "site", 9L, request.getVariables(), null, request.getBusinessKey()))
                .thenReturn(true);
        when(notifyService.send(request.getConfigCode(), "email", 9L, request.getVariables(), request.getEmail(), request.getBusinessKey()))
                .thenReturn(true);
        when(notifyService.send(request.getConfigCode(), "sms", 9L, request.getVariables(), request.getPhone(), request.getBusinessKey()))
                .thenReturn(false);

        Result<Map<String, Boolean>> result = controller.sendToUser(request);

        assertEquals(Map.of("site", true, "email", true, "sms", false), result.getData());
    }

    @Test
    void shouldSkipMissingExternalContactsWithoutBlockingSiteNotification() {
        NotifyService notifyService = mock(NotifyService.class);
        InternalNotifyController controller = new InternalNotifyController(notifyService, new TenantProperties());
        NotifyUserRequestDTO request = request();
        when(notifyService.send(request.getConfigCode(), "site", 9L, request.getVariables(), null, request.getBusinessKey()))
                .thenReturn(true);

        Result<Map<String, Boolean>> result = controller.sendToUser(request);

        assertEquals(Map.of("site", true, "email", false, "sms", false), result.getData());
        verify(notifyService).send(request.getConfigCode(), "site", 9L, request.getVariables(), null, request.getBusinessKey());
        verifyNoMoreInteractions(notifyService);
    }

    @Test
    void shouldContinueAfterOneChannelThrows() {
        NotifyService notifyService = mock(NotifyService.class);
        InternalNotifyController controller = new InternalNotifyController(notifyService, new TenantProperties());
        NotifyUserRequestDTO request = request();
        request.setEmail("customer@example.com");
        request.setPhone("13800138000");
        when(notifyService.send(request.getConfigCode(), "site", 9L, request.getVariables(), null, request.getBusinessKey()))
                .thenReturn(true);
        when(notifyService.send(request.getConfigCode(), "email", 9L, request.getVariables(), request.getEmail(), request.getBusinessKey()))
                .thenThrow(new IllegalStateException("mail unavailable"));
        when(notifyService.send(request.getConfigCode(), "sms", 9L, request.getVariables(), request.getPhone(), request.getBusinessKey()))
                .thenReturn(true);

        Result<Map<String, Boolean>> result = controller.sendToUser(request);

        assertEquals(Map.of("site", true, "email", false, "sms", true), result.getData());
        verify(notifyService).send(request.getConfigCode(), "sms", 9L, request.getVariables(), request.getPhone(), request.getBusinessKey());
    }

    private NotifyUserRequestDTO request() {
        NotifyUserRequestDTO request = new NotifyUserRequestDTO();
        request.setConfigCode("ACCOUNT_NOTICE");
        request.setTenantId(3L);
        request.setUserId(9L);
        request.setBusinessKey("account-notice:100");
        request.setVariables(Map.of("title", "Complete notification flow"));
        return request;
    }
}
