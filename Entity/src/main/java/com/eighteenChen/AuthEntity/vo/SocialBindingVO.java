package com.eighteenChen.AuthEntity.vo;

import lombok.Data;

import java.util.Date;

@Data
public class SocialBindingVO {

    private Long id;

    private String providerType;

    private String providerName;

    private String providerUserId;

    private String nickname;

    private String avatarUrl;

    private String email;

    private String mobile;

    private Date bindTime;

    private Date lastLoginTime;
}
