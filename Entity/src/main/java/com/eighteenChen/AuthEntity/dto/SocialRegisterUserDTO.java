package com.eighteenChen.AuthEntity.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SocialRegisterUserDTO {

    @NotBlank(message = "绑定令牌不能为空")
    private String bindToken;

    @NotBlank(message = "用户名不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_.-]+$", message = "用户名只能包含字母、数字、下划线、点和短横线")
    @Size(min = 3, max = 50, message = "用户名长度必须在3到50个字符之间")
    private String username;

    @NotBlank(message = "昵称不能为空")
    @Size(max = 50, message = "昵称不能超过50个字符")
    private String nickname;

    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱不能超过100个字符")
    private String email;

    @Pattern(regexp = "^$|^[0-9+() -]{6,20}$", message = "手机号格式不正确")
    private String phone;

    @Size(min = 8, max = 64, message = "密码长度必须在8到64个字符之间")
    private String password;

    @AssertTrue(message = "请先同意服务条款和隐私政策")
    private boolean termsAccepted;
}
