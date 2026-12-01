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
public class WechatOpenSocialProviderClient extends AbstractOAuth2ProviderClient {

    private static final String PROVIDER_TYPE = "WECHAT_OPEN";

    @Override
    public String getProviderType() {
        return PROVIDER_TYPE;
    }

    @Override
    public String buildAuthorizeUrl(SocialProvider provider, String state, String clientType) {
        return provider.getAuthorizeUrl()
                + "?appid=" + encode(provider.getClientId())
                + "&redirect_uri=" + encode(provider.getRedirectUri())
                + "&response_type=code"
                + "&scope=" + encode(StrUtil.blankToDefault(provider.getScope(), "snsapi_login"))
                + "&state=" + encode(state)
                + "#wechat_redirect";
    }

    @Override
    public SocialTokenResult exchangeToken(SocialProvider provider, String code) {
        try {
            String tokenUrl = provider.getTokenUrl()
                    + "?appid=" + encode(provider.getClientId())
                    + "&secret=" + encode(provider.getClientSecret())
                    + "&code=" + encode(code)
                    + "&grant_type=authorization_code";
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(tokenUrl))
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ExternalServiceException("\u5fae\u4fe1\u5f00\u653e\u5e73\u53f0", "\u6362\u53d6 access_token \u5931\u8d25: HTTP " + response.statusCode());
            }
            return parseTokenResponse(response.body());
        } catch (ExternalServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalServiceException("\u5fae\u4fe1\u5f00\u653e\u5e73\u53f0", "\u6362\u53d6 access_token \u5931\u8d25: " + e.getMessage());
        }
    }

    SocialTokenResult parseTokenResponse(String responseBody) {
        JSONObject json = JSONObject.parseObject(responseBody);
        if (json.containsKey("errcode") && json.getIntValue("errcode") != 0) {
            throw new ExternalServiceException("\u5fae\u4fe1\u5f00\u653e\u5e73\u53f0",
                    "\u6362\u53d6 access_token \u5931\u8d25: " + json.getString("errmsg"));
        }
        SocialTokenResult result = new SocialTokenResult();
        result.setAccessToken(json.getString("access_token"));
        result.setRefreshToken(json.getString("refresh_token"));
        result.setExpiresIn(json.getLong("expires_in"));
        result.setScope(json.getString("scope"));
        result.setRawResponse(responseBody);
        if (StrUtil.isBlank(result.getAccessToken()) || StrUtil.isBlank(json.getString("openid"))) {
            throw new ExternalServiceException("\u5fae\u4fe1\u5f00\u653e\u5e73\u53f0", "\u6362\u53d6 access_token \u5931\u8d25: access_token \u6216 openid \u4e3a\u7a7a");
        }
        return result;
    }

    @Override
    public SocialUserProfile fetchUserProfile(SocialProvider provider, SocialTokenResult tokenResult) {
        try {
            JSONObject tokenJson = JSONObject.parseObject(tokenResult.getRawResponse());
            String openId = tokenJson.getString("openid");
            String userinfoUrl = provider.getUserinfoUrl()
                    + "?access_token=" + encode(tokenResult.getAccessToken())
                    + "&openid=" + encode(openId)
                    + "&lang=zh_CN";
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(userinfoUrl))
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new ExternalServiceException("\u5fae\u4fe1\u5f00\u653e\u5e73\u53f0", "\u83b7\u53d6\u7528\u6237\u4fe1\u606f\u5931\u8d25: HTTP " + response.statusCode());
            }
            return parseUserProfileResponse(response.body(), openId);
        } catch (ExternalServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalServiceException("\u5fae\u4fe1\u5f00\u653e\u5e73\u53f0", "\u83b7\u53d6\u7528\u6237\u4fe1\u606f\u5931\u8d25: " + e.getMessage());
        }
    }

    SocialUserProfile parseUserProfileResponse(String responseBody, String fallbackOpenId) {
        JSONObject json = JSONObject.parseObject(responseBody);
        if (json.containsKey("errcode") && json.getIntValue("errcode") != 0) {
            throw new ExternalServiceException("\u5fae\u4fe1\u5f00\u653e\u5e73\u53f0", "\u83b7\u53d6\u7528\u6237\u4fe1\u606f\u5931\u8d25: " + json.getString("errmsg"));
        }
        String openId = StrUtil.blankToDefault(json.getString("openid"), fallbackOpenId);
        String unionId = json.getString("unionid");
        SocialUserProfile profile = new SocialUserProfile();
        profile.setProviderType(PROVIDER_TYPE);
        profile.setProviderUserId(StrUtil.blankToDefault(unionId, openId));
        profile.setUnionId(unionId);
        profile.setOpenId(openId);
        profile.setNickname(json.getString("nickname"));
        profile.setAvatarUrl(json.getString("headimgurl"));
        profile.setRawProfileJson(responseBody);
        if (StrUtil.isBlank(profile.getProviderUserId())) {
            throw new ExternalServiceException("\u5fae\u4fe1\u5f00\u653e\u5e73\u53f0", "\u83b7\u53d6\u7528\u6237\u4fe1\u606f\u5931\u8d25: unionid \u548c openid \u5747\u4e3a\u7a7a");
        }
        return profile;
    }
}
