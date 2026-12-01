package com.eighteenChen.ManagementEntity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import lombok.Data;

@Data
public class ConfigSaveDTO {
    private Long id;
    @NotBlank(message = "配置名称不能为空")
    @Size(max = 100, message = "配置名称不能超过100个字符")
    private String name;
    @NotBlank(message = "配置键不能为空")
    @Size(max = 100, message = "配置键不能超过100个字符")
    private String key;
    @Size(max = 500, message = "配置值不能超过500个字符")
    private String value;
    @Pattern(regexp = "^[SBsb]$", message = "参数类型只能是 S(系统内置) 或 B(业务自定义)")
    private String type;
    @Min(value = 0, message = "状态只能是0或1")
    @Max(value = 1, message = "状态只能是0或1")
    private Integer status;
    @Size(max = 500, message = "备注不能超过500个字符")
    private String remark;
    private Long version;
}
