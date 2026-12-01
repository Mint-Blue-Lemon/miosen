package com.eighteenChen.AuthEntity.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class TenantInvitationCreateDTO {

    private Long deptId;

    @Pattern(regexp = "^ROLE_[A-Z0-9_]+$", message = "角色标识格式不正确")
    private String roleFlag = "ROLE_USER";

    @Min(value = 1, message = "最大使用次数不能小于1")
    @Max(value = 1000, message = "最大使用次数不能超过1000")
    private Integer maxUses = 1;

    @Min(value = 1, message = "有效小时数不能小于1")
    @Max(value = 720, message = "有效小时数不能超过720")
    private Integer expireHours = 72;
}
