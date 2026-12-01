package com.eighteenChen.AuthEntity.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.util.Date;

@Data
public class ApiKeyUpdateDTO {
    @NotNull(message = "密钥ID不能为空")
    private Long id;
    private String keyName;
    private Long roleId;
    private String roleFlag;
    private Integer status;
    private Date expireTime;
    private String description;
    private Long version;
}
