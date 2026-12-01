package com.eighteenChen.AuthEntity.vo;

import lombok.Data;

/**
 * Provider 管理列表响应。
 *
 * 密钥只在服务端使用，管理列表不能返回原文。
 */
@Data
public class SocialProviderConfigVO {

    private Long id;
    private String providerType;
    private String providerName;
    private String protocolType;
    private String clientId;
    private String authorizeUrl;
    private String tokenUrl;
    private String userinfoUrl;
    private String scope;
    private String redirectUri;
    private String extraConfig;
    private Integer status;
    private Integer sortNum;
    private Long version;
    private Boolean clientSecretConfigured;
}
