package com.eighteenChen.social;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSONObject;
import com.alipay.api.AlipayClient;
import com.alipay.api.DefaultAlipayClient;
import com.alipay.api.request.AlipaySystemOauthTokenRequest;
import com.alipay.api.request.AlipayUserInfoShareRequest;
import com.alipay.api.response.AlipaySystemOauthTokenResponse;
import com.alipay.api.response.AlipayUserInfoShareResponse;
import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import com.eighteenChen.framework.common.exception.ExternalServiceException;
import org.springframework.stereotype.Component;

@Component
public class AlipaySocialProviderClient extends AbstractOAuth2ProviderClient {

    private static final String PROVIDER_TYPE = "ALIPAY";

    @Override
    public String getProviderType() {
        return PROVIDER_TYPE;
    }

    @Override
    public String buildAuthorizeUrl(SocialProvider provider, String state, String clientType) {
        return provider.getAuthorizeUrl()
                + "?app_id=" + encode(provider.getClientId())
                + "&scope=" + encode(StrUtil.blankToDefault(provider.getScope(), "auth_user"))
                + "&redirect_uri=" + encode(provider.getRedirectUri())
                + "&state=" + encode(state);
    }

    @Override
    public SocialTokenResult exchangeToken(SocialProvider provider, String code) {
        try {
            AlipaySystemOauthTokenRequest request = new AlipaySystemOauthTokenRequest();
            request.setGrantType("authorization_code");
            request.setCode(code);
            AlipaySystemOauthTokenResponse response = createClient(provider, provider.getTokenUrl()).execute(request);
            if (!response.isSuccess() || StrUtil.isBlank(response.getAccessToken())) {
                throw new ExternalServiceException("\u652f\u4ed8\u5b9d", "\u6362\u53d6 access_token \u5931\u8d25: " + responseMessage(response));
            }
            SocialTokenResult result = new SocialTokenResult();
            result.setAccessToken(response.getAccessToken());
            result.setRefreshToken(response.getRefreshToken());
            result.setExpiresIn(parseLong(response.getExpiresIn()));
            result.setRawResponse(response.getBody());
            return result;
        } catch (ExternalServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalServiceException("\u652f\u4ed8\u5b9d", "\u6362\u53d6 access_token \u5931\u8d25: " + e.getMessage());
        }
    }

    @Override
    public SocialUserProfile fetchUserProfile(SocialProvider provider, SocialTokenResult tokenResult) {
        try {
            AlipayUserInfoShareRequest request = new AlipayUserInfoShareRequest();
            AlipayUserInfoShareResponse response = createClient(provider, provider.getUserinfoUrl())
                    .execute(request, tokenResult.getAccessToken());
            if (!response.isSuccess()) {
                throw new ExternalServiceException("\u652f\u4ed8\u5b9d", "\u83b7\u53d6\u7528\u6237\u4fe1\u606f\u5931\u8d25: " + responseMessage(response));
            }
            String openId = response.getOpenId();
            String userId = response.getUserId();
            SocialUserProfile profile = new SocialUserProfile();
            profile.setProviderType(PROVIDER_TYPE);
            profile.setProviderUserId(StrUtil.blankToDefault(openId, userId));
            profile.setOpenId(openId);
            profile.setNickname(response.getNickName());
            profile.setAvatarUrl(response.getAvatar());
            profile.setEmail(response.getEmail());
            profile.setMobile(response.getMobile());
            profile.setRawProfileJson(response.getBody());
            if (StrUtil.isBlank(profile.getProviderUserId())) {
                throw new ExternalServiceException("\u652f\u4ed8\u5b9d", "\u83b7\u53d6\u7528\u6237\u4fe1\u606f\u5931\u8d25: open_id \u548c user_id \u5747\u4e3a\u7a7a");
            }
            return profile;
        } catch (ExternalServiceException e) {
            throw e;
        } catch (Exception e) {
            throw new ExternalServiceException("\u652f\u4ed8\u5b9d", "\u83b7\u53d6\u7528\u6237\u4fe1\u606f\u5931\u8d25: " + e.getMessage());
        }
    }

    AlipayClient createClient(SocialProvider provider, String gatewayUrl) {
        JSONObject extra = JSONObject.parseObject(StrUtil.blankToDefault(provider.getExtraConfig(), "{}"));
        String alipayPublicKey = extra.getString("alipayPublicKey");
        if (StrUtil.hasBlank(provider.getClientId(), provider.getClientSecret(), gatewayUrl, alipayPublicKey)) {
            throw new ExternalServiceException("\u652f\u4ed8\u5b9d", "\u914d\u7f6e\u4e0d\u5b8c\u6574\uff0c\u9700\u8981 appId\u3001\u5e94\u7528\u79c1\u94a5\u3001\u7f51\u5173\u5730\u5740\u548c\u652f\u4ed8\u5b9d\u516c\u94a5");
        }
        String charset = StrUtil.blankToDefault(extra.getString("charset"), "utf-8");
        String signType = StrUtil.blankToDefault(extra.getString("signType"), "RSA2");
        return new DefaultAlipayClient(gatewayUrl, provider.getClientId(), provider.getClientSecret(),
                "json", charset, alipayPublicKey, signType);
    }

    private Long parseLong(String value) {
        if (StrUtil.isBlank(value)) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private String responseMessage(com.alipay.api.AlipayResponse response) {
        return StrUtil.blankToDefault(response.getSubMsg(), response.getMsg());
    }
}
