package com.eighteenChen.social;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONObject;
import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import org.springframework.stereotype.Component;

@Component
public class GenericOidcProviderClient extends AbstractOidcProviderClient {

    private static final String PROVIDER_TYPE = "OIDC_GENERIC";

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
                + "&state=" + encode(state);
    }

    @Override
    public SocialTokenResult exchangeToken(SocialProvider provider, String code) {
        return exchangeOidcToken(provider, code, "OIDC", null);
    }

    @Override
    public SocialUserProfile fetchUserProfile(SocialProvider provider, SocialTokenResult tokenResult) {
        JSONObject extra = JSONObject.parseObject(StrUtil.blankToDefault(provider.getExtraConfig(), "{}"));
        String userIdField = StrUtil.blankToDefault(extra.getString("userIdField"), "sub");
        String nicknameField = StrUtil.blankToDefault(extra.getString("nicknameField"), "name");
        String avatarField = StrUtil.blankToDefault(extra.getString("avatarField"), "picture");
        String emailField = StrUtil.blankToDefault(extra.getString("emailField"), "email");
        String emailVerifiedField = StrUtil.blankToDefault(extra.getString("emailVerifiedField"), "email_verified");
        return fetchOidcUserInfo(provider, tokenResult,
                "OIDC",
                PROVIDER_TYPE,
                userIdField,
                nicknameField,
                avatarField,
                emailField,
                emailVerifiedField);
    }
}
