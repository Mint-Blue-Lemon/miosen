package com.eighteenChen.service;

import com.eighteenChen.framework.common.exception.RateLimitException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.redis.RedisUtils;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import java.util.concurrent.TimeUnit;

import static com.eighteenChen.service.PasswordCaptchaService.Purpose.LOGIN;
import static com.eighteenChen.service.PasswordCaptchaService.Purpose.REGISTER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PasswordCaptchaServiceTest {

    @Test
    void generatesImageAndConsumesOnlyInItsOwnScene() throws Exception {
        RedisUtils redis = mock(RedisUtils.class);
        when(redis.reserveBelowLimit("password-captcha:issue:192.0.2.1", 0, 1, 30, 1, TimeUnit.MINUTES))
                .thenReturn(1L);
        PasswordCaptchaService captcha = new PasswordCaptchaService(redis, true);
        var challenge = captcha.issue(REGISTER, "192.0.2.1");
        var bytes = Base64.getDecoder().decode(challenge.image().substring("data:image/png;base64,".length()));
        assertThat(ImageIO.read(new ByteArrayInputStream(bytes)).getWidth()).isEqualTo(136);
        String key = "password-captcha:REGISTER:" + challenge.id();
        ArgumentCaptor<String> answer = ArgumentCaptor.forClass(String.class);
        verify(redis).setEx(eq(key), answer.capture(), eq(5L), eq(TimeUnit.MINUTES));
        when(redis.getAndDelete(key)).thenReturn(answer.getValue(), null);

        assertThatThrownBy(() -> captcha.verify(LOGIN, challenge.id(), answer.getValue()))
                .isInstanceOf(ValidationException.class);
        captcha.verify(REGISTER, challenge.id(), answer.getValue());
        assertThatThrownBy(() -> captcha.verify(REGISTER, challenge.id(), answer.getValue()))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void disabledCaptchaDoesNotReadRedisAndIssueIsRateLimitedWhenEnabled() {
        RedisUtils redis = mock(RedisUtils.class);
        PasswordCaptchaService disabled = new PasswordCaptchaService(redis, false);
        disabled.verify(LOGIN, null, null);
        assertThatThrownBy(() -> disabled.issue(LOGIN, "192.0.2.1")).isInstanceOf(ValidationException.class);
        verifyNoInteractions(redis);

        when(redis.reserveBelowLimit("password-captcha:issue:192.0.2.1", 0, 1, 30, 1, TimeUnit.MINUTES))
                .thenReturn(-1L);
        assertThatThrownBy(() -> new PasswordCaptchaService(redis, true).issue(LOGIN, "192.0.2.1"))
                .isInstanceOf(RateLimitException.class);
    }
}
