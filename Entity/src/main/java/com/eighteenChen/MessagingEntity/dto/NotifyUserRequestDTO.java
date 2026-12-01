package com.eighteenChen.MessagingEntity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
public class NotifyUserRequestDTO {

    @NotBlank
    private String configCode;

    /**
     * 目标租户。开启租户隔离时必填；关闭租户隔离时可省略，
     * 由 Messaging 侧统一回落到 miosen.tenant.default-tenant-id。
     */
    private Long tenantId;

    @NotNull
    @Positive
    private Long userId;

    private String email;
    private String phone;
    private String businessKey;
    private Map<String, String> variables = new LinkedHashMap<>();
}
