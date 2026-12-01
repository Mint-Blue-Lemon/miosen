package com.eighteenChen.social;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONObject;
import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import com.eighteenChen.framework.common.exception.ExternalServiceException;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

public abstract class AbstractOidcProviderClient extends AbstractOAuth2ProviderClient {

    @Override
    public String getProtocolType() {
        return "OIDC";
    }

    protected SocialTokenResult exchangeOidcToken(SocialProvider provider, String code, String displayName, String extraForm) {
        String form = "grant_type=authorization_code"
                + "&client_id=" + encode(provider.getClientId())
                + "&client_secret=" + encode(provider.getClientSecret())
                + "&code=" + encode(code)
                + "&redirect_uri=" + encode(provider.getRedirectUri())
                + (StrUtil.isBlank(extraForm) ? "" : "&" + extraForm);
        return doExchangeToken(provider, code, displayName, form);
    }

    protected SocialUserProfile fetchOidcUserInfo(SocialProvider provider,
                                                  SocialTokenResult tokenResult,
                                                  String displayName,
                                                  String providerType,
                                                  String userIdField,
                                                  String nicknameField,
                                                  String avatarField,
                                                  String emailField,
                                                  String emailVerifiedField) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(provider.getUserinfoUrl()))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/json")
                    .header("Authorization", "Bearer " + tokenResult.getAccessToken())
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ExternalServiceException(displayName, "获取用户信息失败: HTTP " + response.statusCode());
            }
            JSONObject json = JSONObject.parseObject(response.body());
            if (StrUtil.isNotBlank(emailVerifiedField)
                    && json.containsKey(emailVerifiedField)
                    && !Boolean.TRUE.equals(json.getBoolean(emailVerifiedField))
                    && StrUtil.isNotBlank(json.getString(emailField))) {
                throw new ExternalServiceException(displayName, "邮箱未验证，拒绝登录");
            }
            SocialUserProfile profile = new SocialUserProfile();
            profile.setProviderType(providerType);
            profile.setProviderUserId(json.getString(userIdField));
            profile.setNickname(json.getString(nicknameField));
            profile.setAvatarUrl(json.getString(avatarField));
            profile.setEmail(json.getString(emailField));
            profile.setRawProfileJson(response.body());
            return profile;
        } catch (ExternalServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalServiceException(displayName, "获取用户信息失败: " + e.getMessage());
        }
    }
}
