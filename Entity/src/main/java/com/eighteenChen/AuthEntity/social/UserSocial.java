package com.eighteenChen.AuthEntity.social;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

import java.util.Date;

@Data
@TableName("sys_user_social")
public class UserSocial extends BaseEntity<UserSocial> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String providerType;

    private String providerUserId;

    private String unionId;

    private String openId;

    private String nickname;

    private String avatarUrl;

    private String email;

    private String mobile;

    private String rawProfile;

    private String accessTokenMasked;

    private String refreshTokenMasked;

    private Date tokenExpireAt;

    private Integer bindStatus;

    private Date bindTime;

    private Date lastLoginTime;

    private String lastLoginIp;
}
