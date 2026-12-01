package com.eighteenChen.service;

import com.eighteenChen.AuthEntity.dto.LdapLoginDTO;
import com.eighteenChen.AuthEntity.vo.SocialCallbackResultVO;

public interface IIdentityAuthService {

    SocialCallbackResultVO loginByLdap(LdapLoginDTO request, String device, String ip);

    SocialCallbackResultVO handleSamlAcs(String providerType, String samlResponse, String relayState, String device, String ip);
}
