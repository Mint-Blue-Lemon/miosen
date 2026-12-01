package com.eighteenChen.AuthEntity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SocialProviderSaveDTO {

    private Long id;

    @NotBlank(message = "providerType不能为空")
    private String providerType;

    @NotBlank(message = "providerName不能为空")
    private String providerName;

    private String protocolType;

    @NotBlank(message = "clientId不能为空")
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

    private Long version;
}
