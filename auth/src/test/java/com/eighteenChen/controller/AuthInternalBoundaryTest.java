package com.eighteenChen.controller;

import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class AuthInternalBoundaryTest {

    @Test
    void tokenIssuingAndInspectionEndpointsAreInternalOnly() {
        Set<String> internalMethods = Set.of("login", "checkToken", "getUserId", "getRole", "invalidateToken");

        assertThat(AuthController.class.getDeclaredMethods())
                .filteredOn(method -> internalMethods.contains(method.getName()))
                .hasSize(internalMethods.size())
                .allSatisfy(method -> assertThat(method.isAnnotationPresent(RequiresInternalService.class))
                        .as(method.getName())
                        .isTrue());
    }

    @Test
    void clientRefreshAndLogoutRemainPublicControllerOperations() {
        assertThat(AuthController.class.getDeclaredMethods())
                .filteredOn(method -> Set.of("refreshAccessToken", "logout").contains(method.getName()))
                .allSatisfy(method -> assertThat(method.isAnnotationPresent(RequiresInternalService.class))
                        .as(method.getName())
                        .isFalse());
    }

    @Test
    void smsVerificationControllerIsInternalOnly() {
        assertThat(AliyunCodeController.class.isAnnotationPresent(RequiresInternalService.class)).isTrue();
    }
}
