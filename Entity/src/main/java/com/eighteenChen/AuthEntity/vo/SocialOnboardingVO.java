package com.eighteenChen.AuthEntity.vo;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
public class SocialOnboardingVO {

    private String bindToken;
    private boolean tenantEnabled;
    private boolean tenantContextBound;
    private boolean registrationEnabled;
    private boolean contactVerificationRequired;
    private List<String> allowedActions = new ArrayList<>();
    private SocialBindingVO providerProfile;
}
