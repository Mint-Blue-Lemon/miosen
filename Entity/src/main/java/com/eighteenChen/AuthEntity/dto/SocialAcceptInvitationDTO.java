package com.eighteenChen.AuthEntity.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SocialAcceptInvitationDTO {

    @NotBlank(message = "绑定令牌不能为空")
    private String bindToken;

    @NotBlank(message = "邀请码不能为空")
    private String invitationCode;

    @Valid
    private SocialRegisterUserDTO user;
}
