package com.eighteenChen.service;

import com.eighteenChen.AuthEntity.dto.SocialAcceptInvitationDTO;
import com.eighteenChen.AuthEntity.dto.SocialBindDTO;
import com.eighteenChen.AuthEntity.dto.SocialCompleteProfileDTO;
import com.eighteenChen.AuthEntity.dto.SocialRegisterTenantDTO;
import com.eighteenChen.AuthEntity.dto.SocialRegisterUserDTO;
import com.eighteenChen.AuthEntity.dto.SocialUnbindDTO;
import com.eighteenChen.AuthEntity.dto.TenantInvitationCreateDTO;
import com.eighteenChen.AuthEntity.social.TenantInvitation;
import com.eighteenChen.AuthEntity.vo.SocialAuthorizeVO;
import com.eighteenChen.AuthEntity.vo.SocialBindingVO;
import com.eighteenChen.AuthEntity.vo.SocialCallbackResultVO;
import com.eighteenChen.AuthEntity.vo.SocialOnboardingVO;
import com.eighteenChen.AuthEntity.vo.SocialProviderVO;

import java.util.List;

public interface ISocialAuthService {

    List<SocialProviderVO> listEnabledProviders();

    SocialAuthorizeVO buildAuthorizeUrl(String providerType, String clientType, String tenantCode);

    SocialAuthorizeVO buildBindAuthorizeUrl(String providerType, String clientType);

    SocialCallbackResultVO handleCallback(String providerType, String code, String state, String device, String ip);

    String buildCallbackErrorRedirect(String providerType, String state, String error, String errorDescription);

    SocialOnboardingVO getOnboarding(String bindToken);

    SocialCallbackResultVO bindExistingUser(SocialBindDTO request, String device, String ip);

    SocialCallbackResultVO registerTenant(SocialRegisterTenantDTO request, String device, String ip);

    SocialCallbackResultVO registerUser(SocialRegisterUserDTO request, String device, String ip);

    SocialCallbackResultVO acceptInvitation(SocialAcceptInvitationDTO request, String device, String ip);

    TenantInvitation createInvitation(TenantInvitationCreateDTO request);

    void completeProfile(SocialCompleteProfileDTO request);

    List<SocialBindingVO> listCurrentUserBindings();

    void unbindCurrentUser(SocialUnbindDTO request);
}
