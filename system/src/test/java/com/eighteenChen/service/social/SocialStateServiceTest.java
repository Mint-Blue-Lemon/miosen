package com.eighteenChen.service.social;

import com.alibaba.fastjson2.JSONObject;
import com.eighteenChen.AuthEntity.vo.SocialCallbackResultVO;
import com.eighteenChen.LoginVO;
import com.eighteenChen.framework.common.exception.UnauthorizedException;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.RedisUtils;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SocialStateServiceTest {

    @Test
    void persistsAndRestoresBindingPurposeAndUser() {
        RedisUtils redisUtils = mock(RedisUtils.class);
        SocialStateService service = new SocialStateService(redisUtils);
        ArgumentCaptor<String> keyCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> valueCaptor = ArgumentCaptor.forClass(String.class);

        String state = service.createBindingState("ALIPAY", "admin-web", 12L, 34L);

        verify(redisUtils).setEx(keyCaptor.capture(), valueCaptor.capture(),
                eq(10L), eq(TimeUnit.MINUTES));
        assertThat(keyCaptor.getValue()).isEqualTo(RedisKeys.socialState(state));
        JSONObject stored = JSONObject.parseObject(valueCaptor.getValue());
        assertThat(stored.getString("purpose")).isEqualTo(SocialStateService.PURPOSE_BIND);
        assertThat(stored.getLong("userId")).isEqualTo(34L);
        assertThat(stored.getLong("tenantId")).isEqualTo(12L);

        when(redisUtils.getAndDelete(keyCaptor.getValue())).thenReturn(valueCaptor.getValue(), null);
        SocialStateService.SocialLoginContext context =
                service.validateAndConsumeState("ALIPAY", state);

        assertThat(context.clientType()).isEqualTo("admin-web");
        assertThat(context.tenantId()).isEqualTo(12L);
        assertThat(context.userId()).isEqualTo(34L);
        assertThat(context.isBinding()).isTrue();
        assertThatThrownBy(() -> service.validateAndConsumeState("ALIPAY", state))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void treatsLegacyStateWithoutPurposeAsLogin() {
        RedisUtils redisUtils = mock(RedisUtils.class);
        SocialStateService service = new SocialStateService(redisUtils);
        String state = "legacy-state";
        String key = RedisKeys.socialState(state);
        when(redisUtils.getAndDelete(key)).thenReturn("""
                {"providerType":"WECHAT_OPEN","clientType":"admin-web","tenantId":null}
                """);

        SocialStateService.SocialLoginContext context =
                service.validateAndConsumeState("WECHAT_OPEN", state);

        assertThat(context.purpose()).isEqualTo(SocialStateService.PURPOSE_LOGIN);
        assertThat(context.isBinding()).isFalse();
    }

    @Test
    void loginTicketIsShortLivedAndCannotBeReused() {
        RedisUtils redis = mock(RedisUtils.class);
        SocialStateService service = new SocialStateService(redis);
        SocialCallbackResultVO result = new SocialCallbackResultVO();
        result.setProfileRequired(true);
        LoginVO login = new LoginVO();
        login.setToken("test-access-token");
        login.setRefreshToken("test-refresh-token");
        result.setLogin(login);

        String ticket = service.createLoginTicket(result, "desktop", "192.0.2.1");
        String key = RedisKeys.socialLoginTicket(ticket);
        ArgumentCaptor<String> cached = ArgumentCaptor.forClass(String.class);
        verify(redis).setEx(eq(key), cached.capture(), eq(60L), eq(TimeUnit.SECONDS));
        when(redis.getAndDelete(key)).thenReturn(cached.getValue(), null);

        assertThat(service.exchangeLoginTicket(ticket, "desktop", "192.0.2.1").getLogin()).isEqualTo(login);
        assertThatThrownBy(() -> service.exchangeLoginTicket(ticket, "desktop", "192.0.2.1"))
                .isInstanceOf(UnauthorizedException.class);
        when(redis.getAndDelete(key)).thenReturn(cached.getValue());
        assertThatThrownBy(() -> service.exchangeLoginTicket(ticket, "desktop", "192.0.2.2"))
                .isInstanceOf(UnauthorizedException.class);
    }
}
