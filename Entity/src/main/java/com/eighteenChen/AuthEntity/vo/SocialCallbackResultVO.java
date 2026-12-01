package com.eighteenChen.AuthEntity.vo;

import com.eighteenChen.LoginVO;
import lombok.Data;

import java.util.List;

@Data
public class SocialCallbackResultVO {

    private String status;

    private String bindToken;

    private String redirectUrl;

    private String clientType;

    private SocialBindingVO providerProfile;

    private LoginVO login;

    private List<String> allowedActions;

    private Boolean profileRequired;
}
