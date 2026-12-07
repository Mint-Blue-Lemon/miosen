package com.eighteenChen.controller;

import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.IUserService;
import com.eighteenChen.service.PasswordCaptchaService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class UserControllerLoginTest {

    @Test
    void preservesValidationErrorForInvalidCredentials() {
        IUserService userService = mock(IUserService.class);
        UserController controller = new UserController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "passwordCaptchaService", mock(PasswordCaptchaService.class));
        when(userService.login(any(LoginUser.class)))
                .thenThrow(new ValidationException(Constants.CODE_600, "用户名或密码错误"));

        LoginUser request = new LoginUser();
        request.setUsername("unknown-user");
        request.setPassword("invalid-password");

        Result<?> result = controller.login(request);

        assertThat(result.getCode()).isEqualTo(Constants.CODE_600);
        assertThat(result.getMsg()).isEqualTo("用户名或密码错误");
    }

    @Test
    void rejectsMissingCaptchaBeforePasswordOrDeviceCodeChecks() {
        IUserService userService = mock(IUserService.class);
        PasswordCaptchaService captcha = mock(PasswordCaptchaService.class);
        UserController controller = new UserController();
        ReflectionTestUtils.setField(controller, "userService", userService);
        ReflectionTestUtils.setField(controller, "passwordCaptchaService", captcha);
        doThrow(new ValidationException(Constants.CODE_700, "验证码错误"))
                .when(captcha).verify(PasswordCaptchaService.Purpose.LOGIN, null, null);
        LoginUser request = new LoginUser();
        request.setUsername("tester");
        request.setPassword("test-password");
        request.setCodeType(1);
        request.setCode("123456");

        assertThat(controller.login(request).getCode()).isEqualTo(Constants.CODE_700);
        verifyNoInteractions(userService);
    }
}
