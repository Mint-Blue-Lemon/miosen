package com.eighteenChen.controller;

import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class MessagingSecurityBoundaryTest {

    @Test
    void internalDeliveryAndEmailVerificationCannotBeCalledByGatewayUsers() {
        assertThat(InternalNotifyController.class.isAnnotationPresent(RequiresInternalService.class)).isTrue();
        assertThat(EmailController.class.isAnnotationPresent(RequiresInternalService.class)).isTrue();
    }

    @Test
    void maintenanceControllersRequirePlatformAdministrator() {
        assertThat(List.of(
                NotifyConfigController.class,
                NotifyConfigVarController.class,
                NotifyChannelAccountController.class,
                NotifyChannelTemplateController.class,
                NotifyDeliveryController.class))
                .allSatisfy(type -> assertThat(type.isAnnotationPresent(PlatformAdminOnly.class))
                        .as(type.getSimpleName())
                        .isTrue());
    }

    @Test
    void personalNotificationControllerRemainsAvailableToLoggedInUsers() {
        assertThat(UserNotificationController.class.isAnnotationPresent(PlatformAdminOnly.class)).isFalse();
    }
}
