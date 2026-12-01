package com.eighteenChen.social;

import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class WechatOpenSocialProviderClientTest {

    private final WechatOpenSocialProviderClient client = new WechatOpenSocialProviderClient();

    @Test
    void buildsWechatOpenAuthorizeUrl() {
        SocialProvider provider = new SocialProvider();
        provider.setClientId("wx app");
        provider.setAuthorizeUrl("https://open.weixin.qq.com/connect/qrconnect");
        provider.setRedirectUri("https://example.com/social/callback?source=wechat");
        provider.setScope("snsapi_login");

        String url = client.buildAuthorizeUrl(provider, "state value", "admin-web");

        assertThat(url)
                .startsWith("https://open.weixin.qq.com/connect/qrconnect?")
                .contains("appid=wx+app")
                .contains("redirect_uri=https%3A%2F%2Fexample.com%2Fsocial%2Fcallback%3Fsource%3Dwechat")
                .contains("response_type=code")
                .contains("scope=snsapi_login")
                .contains("state=state+value")
                .endsWith("#wechat_redirect");
    }

    @Test
    void mapsTokenAndProfileUsingUnionIdFirst() {
        SocialTokenResult token = client.parseTokenResponse("""
                {"access_token":"token","expires_in":7200,"refresh_token":"refresh","openid":"openid-1","scope":"snsapi_login","unionid":"union-1"}
                """);
        SocialUserProfile profile = client.parseUserProfileResponse("""
                {"openid":"openid-1","nickname":"Test User","headimgurl":"https://img.example/avatar","unionid":"union-1"}
                """, "fallback-openid");

        assertThat(token.getAccessToken()).isEqualTo("token");
        assertThat(token.getExpiresIn()).isEqualTo(7200L);
        assertThat(profile.getProviderType()).isEqualTo("WECHAT_OPEN");
        assertThat(profile.getProviderUserId()).isEqualTo("union-1");
        assertThat(profile.getUnionId()).isEqualTo("union-1");
        assertThat(profile.getOpenId()).isEqualTo("openid-1");
        assertThat(profile.getNickname()).isEqualTo("Test User");
    }
}
