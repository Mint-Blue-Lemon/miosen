package com.eighteenChen.controller;

import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.assertj.core.api.Assertions.assertThat;

class UserInternalBoundaryTest {

    @Test
    void userContactEndpointIsInternalOnly() {
        var method = Arrays.stream(UserController.class.getDeclaredMethods())
                .filter(candidate -> candidate.getName().equals("findContact"))
                .findFirst()
                .orElseThrow();

        assertThat(method.isAnnotationPresent(RequiresInternalService.class)).isTrue();
        assertThat(method.getParameterCount())
                .as("租户身份应由已验签的请求上下文提供，而不是由控制器直接接收请求头")
                .isEqualTo(1);
    }
}
