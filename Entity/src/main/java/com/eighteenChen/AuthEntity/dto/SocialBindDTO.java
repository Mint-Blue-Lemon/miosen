package com.eighteenChen.AuthEntity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SocialBindDTO {

    @NotBlank(message = "绑定令牌不能为空")
    private String bindToken;

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;

    /** 授权开始时未提供企业编码时必填。 */
    private String tenantCode;
}
