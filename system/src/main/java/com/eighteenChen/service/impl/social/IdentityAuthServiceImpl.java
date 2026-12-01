package com.eighteenChen.service.impl.social;

import com.eighteenChen.AuthEntity.dto.LdapLoginDTO;
import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialCallbackResultVO;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.mapper.SocialProviderMapper;
import com.eighteenChen.service.IIdentityAuthService;
import org.springframework.stereotype.Service;

@Service
public class IdentityAuthServiceImpl implements IIdentityAuthService {

    private final SocialProviderMapper socialProviderMapper;

    public IdentityAuthServiceImpl(SocialProviderMapper socialProviderMapper) {
        this.socialProviderMapper = socialProviderMapper;
    }

    @Override
    public SocialCallbackResultVO loginByLdap(LdapLoginDTO request, String device, String ip) {
        SocialProvider provider = socialProviderMapper.selectByProviderType(request.getProviderType());
        if (provider == null || provider.getStatus() == null || provider.getStatus() != 1) {
            throw new ValidationException(Constants.CODE_603, "LDAP Provider 未启用: " + request.getProviderType());
        }
        throw new ValidationException(Constants.CODE_603, "LDAP 登录链路骨架已就位，待接入真实目录服务校验");
    }

    @Override
    public SocialCallbackResultVO handleSamlAcs(String providerType, String samlResponse, String relayState, String device, String ip) {
        SocialProvider provider = socialProviderMapper.selectByProviderType(providerType);
        if (provider == null || provider.getStatus() == null || provider.getStatus() != 1) {
            throw new ValidationException(Constants.CODE_603, "SAML Provider 未启用: " + providerType);
        }
        throw new ValidationException(Constants.CODE_603, "SAML ACS 骨架已就位，待接入 Assertion 解析与签名校验");
    }
}
