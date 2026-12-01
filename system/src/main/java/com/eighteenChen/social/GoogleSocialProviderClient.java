package com.eighteenChen.social;

import cn.hutool.core.util.StrUtil;
import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import org.springframework.stereotype.Component;

@Component
public class GoogleSocialProviderClient extends AbstractOidcProviderClient {

    private static final String PROVIDER_TYPE = "GOOGLE";

    @Override
    public String getProviderType() {
        return PROVIDER_TYPE;
    }

    @Override
    public String buildAuthorizeUrl(SocialProvider provider, String state, String clientType) {
        String scope = StrUtil.isNotBlank(provider.getScope()) ? provider.getScope() : "openid profile email";
        return provider.getAuthorizeUrl()
                + "?client_id=" + encode(provider.getClientId())
                + "&redirect_uri=" + encode(provider.getRedirectUri())
                + "&response_type=code"
                + "&scope=" + encode(scope)
                + "&access_type=offline"
                + "&prompt=consent"
                + "&state=" + encode(state);
    }

    @Override
    public SocialTokenResult exchangeToken(SocialProvider provider, String code) {
        return exchangeOidcToken(provider, code, "Google", null);
    }

    @Override
    public SocialUserProfile fetchUserProfile(SocialProvider provider, SocialTokenResult tokenResult) {
        return fetchOidcUserInfo(provider, tokenResult,
                "Google",
                PROVIDER_TYPE,
                "sub",
                "name",
                "picture",
                "email",
                "email_verified");
    }
}
