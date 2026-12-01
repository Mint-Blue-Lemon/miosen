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
public class WecomSocialProviderClient extends AbstractOAuth2ProviderClient {

    private static final String PROVIDER_TYPE = "WECOM";

    @Override
    public String getProviderType() {
        return PROVIDER_TYPE;
    }

    @Override
    public String buildAuthorizeUrl(SocialProvider provider, String state, String clientType) {
        JSONObject extra = JSONObject.parseObject(StrUtil.blankToDefault(provider.getExtraConfig(), "{}"));
        String corpId = extra.getString("corpId");
        String agentId = extra.getString("agentId");
        return provider.getAuthorizeUrl()
                + "?appid=" + encode(corpId)
                + "&redirect_uri=" + encode(provider.getRedirectUri())
                + "&response_type=code"
                + "&scope=" + encode(StrUtil.blankToDefault(provider.getScope(), "snsapi_base"))
                + "&state=" + encode(state)
                + (StrUtil.isNotBlank(agentId) ? "&agentid=" + encode(agentId) : "")
                + "#wechat_redirect";
    }

    @Override
    public SocialTokenResult exchangeToken(SocialProvider provider, String code) {
        try {
            JSONObject extra = JSONObject.parseObject(StrUtil.blankToDefault(provider.getExtraConfig(), "{}"));
            String corpId = extra.getString("corpId");
            String corpSecret = StrUtil.blankToDefault(extra.getString("corpSecret"), provider.getClientSecret());
            String tokenUrl = provider.getTokenUrl() + "?corpid=" + encode(corpId) + "&corpsecret=" + encode(corpSecret);
            HttpRequest tokenRequest = HttpRequest.newBuilder()
                    .uri(URI.create(tokenUrl))
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> tokenResponse = httpClient.send(tokenRequest, HttpResponse.BodyHandlers.ofString());
            JSONObject tokenJson = JSONObject.parseObject(tokenResponse.body());
            if (!Integer.valueOf(0).equals(tokenJson.getInteger("errcode"))) {
                throw new ExternalServiceException("企业微信", "获取企业 access_token 失败: " + tokenJson.getString("errmsg"));
            }
            SocialTokenResult result = new SocialTokenResult();
            result.setAccessToken(tokenJson.getString("access_token"));
            result.setRawResponse(tokenResponse.body());
            result.setRefreshToken(code);
            return result;
        } catch (ExternalServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalServiceException("企业微信", "获取企业 access_token 失败: " + e.getMessage());
        }
    }

    @Override
    public SocialUserProfile fetchUserProfile(SocialProvider provider, SocialTokenResult tokenResult) {
        try {
            String url = provider.getUserinfoUrl()
                    + "?access_token=" + encode(tokenResult.getAccessToken())
                    + "&code=" + encode(tokenResult.getRefreshToken());
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Accept", "application/json")
                    .GET()
                    .build();
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            JSONObject json = JSONObject.parseObject(response.body());
            if (!Integer.valueOf(0).equals(json.getInteger("errcode"))) {
                throw new ExternalServiceException("企业微信", "获取用户信息失败: " + json.getString("errmsg"));
            }
            SocialUserProfile profile = new SocialUserProfile();
            profile.setProviderType(PROVIDER_TYPE);
            profile.setProviderUserId(json.getString("UserId"));
            profile.setRawProfileJson(response.body());
            return profile;
        } catch (ExternalServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalServiceException("企业微信", "获取用户信息失败: " + e.getMessage());
        }
    }
}
