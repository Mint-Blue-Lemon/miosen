package com.eighteenChen.social;

import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import org.springframework.stereotype.Component;

@Component
public class SamlIdentityProviderClient implements IdentityProviderClient {

    private static final String PROVIDER_TYPE = "SAML";

    @Override
    public String getProviderType() {
        return PROVIDER_TYPE;
    }

    @Override
    public String getProtocolType() {
        return "SAML";
    }

    @Override
    public String buildLoginEntry(SocialProvider provider, String state, String clientType) {
        throw new ValidationException(Constants.CODE_603, "SAML 需要独立的 SSO/ACS 流程，当前未通过该接口实现");
    }

    @Override
    public SocialTokenResult exchangeToken(SocialProvider provider, String code) {
        throw new ValidationException(Constants.CODE_603, "SAML 不支持 token 交换流程");
    }

    @Override
    public SocialUserProfile resolveIdentity(SocialProvider provider, SocialTokenResult tokenResult) {
        throw new ValidationException(Constants.CODE_603, "SAML 需要通过 Assertion 解析身份");
    }
}
