package com.eighteenChen.AuthEntity.vo;

import lombok.Data;

@Data
public class SocialAuthorizeVO {

    private String providerType;

    private String authorizeUrl;
}
