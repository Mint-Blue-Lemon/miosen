package com.eighteenChen.UserEntity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.Date;

@Data
public class TenantSaveDTO {

    private Long id;

    @NotBlank(message = "租户编码不能为空")
    @Pattern(regexp = "^[A-Za-z0-9_-]+$", message = "租户编码只能包含字母、数字、下划线和短横线")
    @Size(max = 50, message = "租户编码不能超过50个字符")
    private String tenantCode;

    @NotBlank(message = "租户名称不能为空")
    @Size(max = 100, message = "租户名称不能超过100个字符")
    private String name;

    @Size(max = 50, message = "联系人不能超过50个字符")
    private String contactName;

    @Size(max = 20, message = "联系电话不能超过20个字符")
    private String contactPhone;

    @Size(max = 255, message = "域名不能超过255个字符")
    private String domain;

    @Size(max = 500, message = "Logo地址不能超过500个字符")
    private String logoUrl;

    private Date expireTime;

    private Integer status = 0;

    @Size(max = 500, message = "备注不能超过500个字符")
    private String remark;

    private Long version;
}
