package com.eighteenChen.AuthEntity.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

/** 普通账号注册只接受个人资料和企业开通信息，不接受角色、用户 ID 或租户 ID。 */
@Data
public class PasswordRegisterDTO {
    @lombok.ToString.Exclude
    private String captchaId;
    @lombok.ToString.Exclude
    private String captchaCode;
    @NotBlank(message = "用户名不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_.-]{3,50}$", message = "用户名须为3到50位字母、数字、下划线、点或短横线")
    private String username;
    @NotBlank(message = "昵称不能为空")
    @Size(max = 50, message = "昵称不能超过50个字符")
    private String nickname;
    @NotBlank(message = "密码不能为空")
    @Size(min = 8, max = 64, message = "密码长度必须在8到64个字符之间")
    private String password;
    @Email(message = "邮箱格式不正确")
    @Size(max = 100, message = "邮箱不能超过100个字符")
    private String email;
    @Pattern(regexp = "^$|^[0-9+() -]{6,20}$", message = "手机号格式不正确")
    private String phone;
    @Size(max = 100, message = "企业名称不能超过100个字符")
    private String tenantName;
    @Pattern(regexp = "^$|^[A-Za-z0-9_-]{3,50}$", message = "企业编码须为3到50位字母、数字、下划线或短横线")
    private String tenantCode;
    @AssertTrue(message = "请先同意服务条款和隐私政策")
    private boolean termsAccepted;
}
