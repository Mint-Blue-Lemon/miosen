package com.eighteenChen.service.social;

import com.alibaba.fastjson2.JSONObject;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.RedisUtils;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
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

        when(redisUtils.get(keyCaptor.getValue())).thenReturn(valueCaptor.getValue());
        SocialStateService.SocialLoginContext context =
                service.validateAndConsumeState("ALIPAY", state);

        assertThat(context.clientType()).isEqualTo("admin-web");
        assertThat(context.tenantId()).isEqualTo(12L);
        assertThat(context.userId()).isEqualTo(34L);
        assertThat(context.isBinding()).isTrue();
        verify(redisUtils).delete(keyCaptor.getValue());
    }

    @Test
    void treatsLegacyStateWithoutPurposeAsLogin() {
        RedisUtils redisUtils = mock(RedisUtils.class);
        SocialStateService service = new SocialStateService(redisUtils);
        String state = "legacy-state";
        String key = RedisKeys.socialState(state);
        when(redisUtils.get(key)).thenReturn("""
                {"providerType":"WECHAT_OPEN","clientType":"admin-web","tenantId":null}
                """);

        SocialStateService.SocialLoginContext context =
                service.validateAndConsumeState("WECHAT_OPEN", state);

        assertThat(context.purpose()).isEqualTo(SocialStateService.PURPOSE_LOGIN);
        assertThat(context.isBinding()).isFalse();
    }
}
