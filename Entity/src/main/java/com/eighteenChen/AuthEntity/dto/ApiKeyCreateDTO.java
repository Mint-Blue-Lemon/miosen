package com.eighteenChen.AuthEntity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.Date;

@Data
public class ApiKeyCreateDTO {
    @NotBlank(message = "密钥名称不能为空")
    private String keyName;
    private Long roleId;
    @NotBlank(message = "角色标识不能为空")
    private String roleFlag;
    private Date expireTime;
    private String description;
}
