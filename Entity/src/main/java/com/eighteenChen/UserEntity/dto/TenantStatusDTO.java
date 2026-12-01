package com.eighteenChen.UserEntity.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class TenantStatusDTO {

    @NotNull(message = "租户ID不能为空")
    private Long id;

    @NotNull(message = "租户状态不能为空")
    private Integer status;

    private Long version;
}
