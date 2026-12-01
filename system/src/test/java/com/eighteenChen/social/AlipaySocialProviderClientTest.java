package com.eighteenChen.social;

import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.framework.common.exception.ExternalServiceException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AlipaySocialProviderClientTest {

    private final AlipaySocialProviderClient client = new AlipaySocialProviderClient();

    @Test
    void buildsAlipayAuthorizeUrl() {
        SocialProvider provider = provider();

        String url = client.buildAuthorizeUrl(provider, "state value", "admin-web");

        assertThat(url)
                .startsWith("https://openauth.alipay.com/oauth2/publicAppAuthorize.htm?")
                .contains("app_id=app-id")
                .contains("scope=auth_user")
                .contains("redirect_uri=https%3A%2F%2Fexample.com%2Fsocial%2Fcallback")
                .contains("state=state+value");
    }

    @Test
    void createsSdkClientFromProviderAndExtraConfig() {
        SocialProvider provider = provider();

        assertThat(client.createClient(provider, provider.getTokenUrl())).isNotNull();
    }

    @Test
    void rejectsMissingAlipayPublicKey() {
        SocialProvider provider = provider();
        provider.setExtraConfig("{}");

        assertThatThrownBy(() -> client.createClient(provider, provider.getTokenUrl()))
                .isInstanceOf(ExternalServiceException.class)
                .hasMessageContaining("\u652f\u4ed8\u5b9d\u516c\u94a5");
    }

    private SocialProvider provider() {
        SocialProvider provider = new SocialProvider();
        provider.setClientId("app-id");
        provider.setClientSecret("app-private-key");
        provider.setAuthorizeUrl("https://openauth.alipay.com/oauth2/publicAppAuthorize.htm");
        provider.setTokenUrl("https://openapi.alipay.com/gateway.do");
        provider.setUserinfoUrl("https://openapi.alipay.com/gateway.do");
        provider.setScope("auth_user");
        provider.setRedirectUri("https://example.com/social/callback");
        provider.setExtraConfig("{\"signType\":\"RSA2\",\"charset\":\"utf-8\",\"alipayPublicKey\":\"alipay-public-key\"}");
        return provider;
    }
}
