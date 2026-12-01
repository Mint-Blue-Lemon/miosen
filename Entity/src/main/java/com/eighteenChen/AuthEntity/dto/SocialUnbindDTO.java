package com.eighteenChen.AuthEntity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SocialUnbindDTO {

    @NotBlank(message = "providerType不能为空")
    private String providerType;
}
