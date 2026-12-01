package com.eighteenChen.ManagementEntity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import lombok.Data;

@Data
public class DictTypeSaveDTO {
    private Long id;
    @NotBlank(message = "字典名称不能为空")
    @Size(max = 100, message = "字典名称不能超过100个字符")
    private String name;
    @NotBlank(message = "字典类型不能为空")
    @Size(max = 100, message = "字典类型不能超过100个字符")
    private String type;
    @Pattern(regexp = "^[LTlt]$", message = "字典数据类型只能是 L(列表) 或 T(树形)")
    private String dataType;
    @Min(value = 0, message = "状态只能是0或1")
    @Max(value = 1, message = "状态只能是0或1")
    private Integer status;
    @Size(max = 500, message = "备注不能超过500个字符")
    private String remark;
    private Long version;
}
