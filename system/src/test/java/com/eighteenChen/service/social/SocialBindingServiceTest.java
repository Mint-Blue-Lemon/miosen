package com.eighteenChen.service.social;

import com.eighteenChen.AuthEntity.social.UserSocial;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.mapper.UserSocialMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SocialBindingServiceTest {

    @Test
    void refusesToMoveAnActiveIdentityToAnotherUser() {
        UserSocialMapper mapper = mock(UserSocialMapper.class);
        SocialBindingService service = new SocialBindingService(mapper);
        SocialUserProfile profile = profile();
        UserSocial existed = new UserSocial();
        existed.setId(10L);
        existed.setUserId(100L);
        existed.setBindStatus(1);
        when(mapper.selectByProviderTypeAndProviderUserId("WECHAT_OPEN", "union-1"))
                .thenReturn(existed);

        assertThatThrownBy(() -> service.bindUser(200L, profile, "127.0.0.1"))
                .isInstanceOf(ValidationException.class)
                .hasMessageContaining("\u5df2\u7ed1\u5b9a\u5176\u4ed6\u7528\u6237");

        verify(mapper, never()).updateById(existed);
    }

    private SocialUserProfile profile() {
        SocialUserProfile profile = new SocialUserProfile();
        profile.setProviderType("WECHAT_OPEN");
        profile.setProviderUserId("union-1");
        profile.setUnionId("union-1");
        profile.setOpenId("openid-1");
        return profile;
    }
}
