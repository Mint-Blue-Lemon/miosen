package com.eighteenChen.AuthEntity.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SocialRegisterTenantDTO {

    @NotBlank(message = "绑定令牌不能为空")
    private String bindToken;

    @NotBlank(message = "企业编码不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "企业编码只能包含字母、数字、下划线和短横线")
    @Size(min = 3, max = 50, message = "企业编码长度必须在3到50个字符之间")
    private String tenantCode;

    @NotBlank(message = "企业名称不能为空")
    @Size(max = 100, message = "企业名称不能超过100个字符")
    private String tenantName;

    @Valid
    private SocialRegisterUserDTO user;
}
