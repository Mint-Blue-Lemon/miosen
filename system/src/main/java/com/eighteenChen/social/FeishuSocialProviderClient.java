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
public class FeishuSocialProviderClient extends AbstractOAuth2ProviderClient {

    private static final String PROVIDER_TYPE = "FEISHU";

    @Override
    public String getProviderType() {
        return PROVIDER_TYPE;
    }

    @Override
    public String buildAuthorizeUrl(SocialProvider provider, String state, String clientType) {
        return provider.getAuthorizeUrl()
                + "?app_id=" + encode(provider.getClientId())
                + "&redirect_uri=" + encode(provider.getRedirectUri())
                + "&state=" + encode(state);
    }

    @Override
    public SocialTokenResult exchangeToken(SocialProvider provider, String code) {
        try {
            JSONObject payload = new JSONObject();
            payload.put("grant_type", "authorization_code");
            payload.put("code", code);
            payload.put("client_id", provider.getClientId());
            payload.put("client_secret", provider.getClientSecret());
            payload.put("redirect_uri", provider.getRedirectUri());
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(provider.getTokenUrl()))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload.toJSONString()))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JSONObject json = JSONObject.parseObject(response.body());
            JSONObject data = json.getJSONObject("data");
            if (data == null || StrUtil.isBlank(data.getString("access_token"))) {
                throw new ExternalServiceException("飞书", "换取 access_token 失败");
            }
            SocialTokenResult result = new SocialTokenResult();
            result.setAccessToken(data.getString("access_token"));
            result.setRefreshToken(data.getString("refresh_token"));
            result.setRawResponse(response.body());
            return result;
        } catch (ExternalServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalServiceException("飞书", "换取 access_token 失败: " + e.getMessage());
        }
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
            JSONObject data = json.getJSONObject("data");
            if (data == null) {
                throw new ExternalServiceException("飞书", "获取用户信息失败");
            }
            SocialUserProfile profile = new SocialUserProfile();
            profile.setProviderType(PROVIDER_TYPE);
            profile.setProviderUserId(data.getString("union_id"));
            profile.setNickname(StrUtil.blankToDefault(data.getString("name"), data.getString("en_name")));
            profile.setAvatarUrl(data.getString("avatar_url"));
            profile.setEmail(data.getString("email"));
            profile.setMobile(data.getString("mobile"));
            profile.setRawProfileJson(response.body());
            return profile;
        } catch (ExternalServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalServiceException("飞书", "获取用户信息失败: " + e.getMessage());
        }
    }
}
