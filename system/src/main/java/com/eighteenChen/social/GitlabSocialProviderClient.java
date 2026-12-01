package com.eighteenChen.social;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONObject;
import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import com.eighteenChen.framework.common.exception.ExternalServiceException;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
public class GitlabSocialProviderClient implements SocialProviderClient {

    private static final String PROVIDER_TYPE = "GITLAB";

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    @Override
    public String getProviderType() {
        return PROVIDER_TYPE;
    }

    @Override
    public String buildAuthorizeUrl(SocialProvider provider, String state, String clientType) {
        String scope = StrUtil.isNotBlank(provider.getScope()) ? provider.getScope() : "read_user openid profile email";
        return provider.getAuthorizeUrl()
                + "?client_id=" + encode(provider.getClientId())
                + "&redirect_uri=" + encode(provider.getRedirectUri())
                + "&response_type=code"
                + "&scope=" + encode(scope)
                + "&state=" + encode(state);
    }

    @Override
    public SocialTokenResult exchangeToken(SocialProvider provider, String code) {
        try {
            String form = "grant_type=authorization_code"
                    + "&client_id=" + encode(provider.getClientId())
                    + "&client_secret=" + encode(provider.getClientSecret())
                    + "&code=" + encode(code)
                    + "&redirect_uri=" + encode(provider.getRedirectUri());
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(provider.getTokenUrl()))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ExternalServiceException("GitLab", "换取 access_token 失败: HTTP " + response.statusCode());
            }
            JSONObject json = JSONObject.parseObject(response.body());
            SocialTokenResult result = new SocialTokenResult();
            result.setAccessToken(json.getString("access_token"));
            result.setRefreshToken(json.getString("refresh_token"));
            result.setTokenType(json.getString("token_type"));
            result.setScope(json.getString("scope"));
            result.setRawResponse(response.body());
            if (StrUtil.isBlank(result.getAccessToken())) {
                throw new ExternalServiceException("GitLab", "换取 access_token 失败: access_token 为空");
            }
            return result;
        } catch (ExternalServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalServiceException("GitLab", "换取 access_token 失败: " + e.getMessage());
        }
    }

    @Override
    public SocialUserProfile fetchUserProfile(SocialProvider provider, SocialTokenResult tokenResult) {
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
                throw new ExternalServiceException("GitLab", "获取用户信息失败: HTTP " + response.statusCode());
            }
            JSONObject json = JSONObject.parseObject(response.body());
            SocialUserProfile profile = new SocialUserProfile();
            profile.setProviderType(PROVIDER_TYPE);
            profile.setProviderUserId(String.valueOf(json.getLong("id")));
            profile.setNickname(json.getString("name"));
            if (StrUtil.isBlank(profile.getNickname())) {
                profile.setNickname(json.getString("username"));
            }
            profile.setAvatarUrl(json.getString("avatar_url"));
            profile.setEmail(json.getString("email"));
            profile.setRawProfileJson(response.body());
            return profile;
        } catch (ExternalServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalServiceException("GitLab", "获取用户信息失败: " + e.getMessage());
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }
}
