package com.eighteenChen.social;

import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;

public interface SocialProviderClient extends IdentityProviderClient {

    @Override
    default String getProtocolType() {
        return "OAUTH2";
    }

    @Override
    default String buildLoginEntry(SocialProvider provider, String state, String clientType) {
        return buildAuthorizeUrl(provider, state, clientType);
    }

    @Override
    default SocialUserProfile resolveIdentity(SocialProvider provider, SocialTokenResult tokenResult) {
        return fetchUserProfile(provider, tokenResult);
    }

    String buildAuthorizeUrl(SocialProvider provider, String state, String clientType);

    SocialTokenResult exchangeToken(SocialProvider provider, String code);

    SocialUserProfile fetchUserProfile(SocialProvider provider, SocialTokenResult tokenResult);
}
