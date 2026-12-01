package com.eighteenChen.AuthEntity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LdapLoginDTO {

    @NotBlank(message = "providerType不能为空")
    private String providerType;

    @NotBlank(message = "用户名不能为空")
    private String username;

    @NotBlank(message = "密码不能为空")
    private String password;
}
