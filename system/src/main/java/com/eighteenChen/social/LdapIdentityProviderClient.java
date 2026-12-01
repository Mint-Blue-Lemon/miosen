package com.eighteenChen.social;

import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import org.springframework.stereotype.Component;

@Component
public class LdapIdentityProviderClient implements IdentityProviderClient {

    private static final String PROVIDER_TYPE = "LDAP";

    @Override
    public String getProviderType() {
        return PROVIDER_TYPE;
    }

    @Override
    public String getProtocolType() {
        return "LDAP";
    }

    @Override
    public String buildLoginEntry(SocialProvider provider, String state, String clientType) {
        throw new ValidationException(Constants.CODE_603, "LDAP 不支持授权跳转式登录，请使用独立 LDAP 登录入口");
    }

    @Override
    public SocialTokenResult exchangeToken(SocialProvider provider, String code) {
        throw new ValidationException(Constants.CODE_603, "LDAP 不支持 token 交换流程");
    }

    @Override
    public SocialUserProfile resolveIdentity(SocialProvider provider, SocialTokenResult tokenResult) {
        throw new ValidationException(Constants.CODE_603, "LDAP 请通过独立用户名密码校验流程解析身份");
    }
}
