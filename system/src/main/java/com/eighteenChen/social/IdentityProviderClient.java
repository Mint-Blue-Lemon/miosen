package com.eighteenChen.social;

import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;

public interface IdentityProviderClient {

    String getProviderType();

    String getProtocolType();

    String buildLoginEntry(SocialProvider provider, String state, String clientType);

    SocialTokenResult exchangeToken(SocialProvider provider, String code);

    SocialUserProfile resolveIdentity(SocialProvider provider, SocialTokenResult tokenResult);
}
