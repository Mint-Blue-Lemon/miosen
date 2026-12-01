package com.eighteenChen.AuthEntity.social;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

@Data
@TableName("sys_social_provider")
public class SocialProvider extends BaseEntity<SocialProvider> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String providerType;

    private String providerName;

    private String protocolType;

    private String clientId;

    private String clientSecret;

    private String authorizeUrl;

    private String tokenUrl;

    private String userinfoUrl;

    private String scope;

    private String redirectUri;

    private String extraConfig;

    private Integer status;

    private Integer sortNum;
}
