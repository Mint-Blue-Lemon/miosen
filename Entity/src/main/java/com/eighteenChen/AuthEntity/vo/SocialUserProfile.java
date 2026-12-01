package com.eighteenChen.AuthEntity.vo;

import lombok.Data;

@Data
public class SocialUserProfile {

    private String providerType;

    private String providerUserId;

    private String unionId;

    private String openId;

    private String nickname;

    private String avatarUrl;

    private String email;

    private String mobile;

    private String rawProfileJson;
}
