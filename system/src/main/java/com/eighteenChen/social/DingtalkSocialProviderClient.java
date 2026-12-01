package com.eighteenChen.social;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONObject;
import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import com.eighteenChen.framework.common.exception.ExternalServiceException;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@Component
public class DingtalkSocialProviderClient extends AbstractOAuth2ProviderClient {

    private static final String PROVIDER_TYPE = "DINGTALK";

    @Override
    public String getProviderType() {
        return PROVIDER_TYPE;
    }

    @Override
    public String buildAuthorizeUrl(SocialProvider provider, String state, String clientType) {
        return provider.getAuthorizeUrl()
                + "?client_id=" + encode(provider.getClientId())
                + "&redirect_uri=" + encode(provider.getRedirectUri())
                + "&response_type=code"
                + "&scope=" + encode(StrUtil.blankToDefault(provider.getScope(), "openid"))
                + "&state=" + encode(state);
    }

    @Override
    public SocialTokenResult exchangeToken(SocialProvider provider, String code) {
        String form = "grant_type=authorization_code"
                + "&client_id=" + encode(provider.getClientId())
                + "&client_secret=" + encode(provider.getClientSecret())
                + "&code=" + encode(code)
                + "&redirect_uri=" + encode(provider.getRedirectUri());
        return doExchangeToken(provider, code, "钉钉", form);
    }

    @Override
    public SocialUserProfile fetchUserProfile(SocialProvider provider, SocialTokenResult tokenResult) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(provider.getUserinfoUrl()))
                    .header("Accept", "application/json")
                    .header("Authorization", "Bearer " + tokenResult.getAccessToken())
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JSONObject json = JSONObject.parseObject(response.body());
            SocialUserProfile profile = new SocialUserProfile();
            profile.setProviderType(PROVIDER_TYPE);
            profile.setProviderUserId(StrUtil.blankToDefault(json.getString("sub"), json.getString("unionId")));
            profile.setNickname(StrUtil.blankToDefault(json.getString("nick"), json.getString("name")));
            profile.setAvatarUrl(json.getString("avatarUrl"));
            profile.setEmail(json.getString("email"));
            profile.setMobile(json.getString("mobile"));
            profile.setRawProfileJson(response.body());
            return profile;
        } catch (Exception e) {
            throw new ExternalServiceException("钉钉", "获取用户信息失败: " + e.getMessage());
        }
    }
}
