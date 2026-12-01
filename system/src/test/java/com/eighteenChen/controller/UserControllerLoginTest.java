package com.eighteenChen.controller;

import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.IUserService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class UserControllerLoginTest {

    @Test
    void preservesValidationErrorForInvalidCredentials() {
        IUserService userService = mock(IUserService.class);
        UserController controller = new UserController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        when(userService.login(any(LoginUser.class)))
                .thenThrow(new ValidationException(Constants.CODE_600, "用户名或密码错误"));

        LoginUser request = new LoginUser();
        request.setUsername("unknown-user");
        request.setPassword("invalid-password");

        Result<?> result = controller.login(request);

        assertThat(result.getCode()).isEqualTo(Constants.CODE_600);
        assertThat(result.getMsg()).isEqualTo("用户名或密码错误");
    }
}
