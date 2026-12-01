package com.eighteenChen.social;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONObject;
import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.framework.common.exception.ExternalServiceException;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public abstract class AbstractOAuth2ProviderClient implements SocialProviderClient {

    protected final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    protected String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    protected SocialTokenResult doExchangeToken(SocialProvider provider, String code, String displayName, String form) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(provider.getTokenUrl()))
                    .timeout(Duration.ofSeconds(15))
                    .header("Accept", "application/json")
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ExternalServiceException(displayName, "换取 access_token 失败: HTTP " + response.statusCode());
            }
            JSONObject json = JSONObject.parseObject(response.body());
            SocialTokenResult result = new SocialTokenResult();
            result.setAccessToken(json.getString("access_token"));
            result.setRefreshToken(json.getString("refresh_token"));
            result.setTokenType(json.getString("token_type"));
            result.setScope(json.getString("scope"));
            result.setRawResponse(response.body());
            if (StrUtil.isBlank(result.getAccessToken())) {
                throw new ExternalServiceException(displayName, "换取 access_token 失败: access_token 为空");
            }
            return result;
        } catch (ExternalServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalServiceException(displayName, "换取 access_token 失败: " + e.getMessage());
        }
    }
}
