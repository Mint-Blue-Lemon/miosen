package com.eighteenChen.AuthEntity.vo;

import lombok.Data;

@Data
public class SocialProviderVO {

    private String providerType;

    private String providerName;

    private String icon;

    private String authorizeMode;
}
