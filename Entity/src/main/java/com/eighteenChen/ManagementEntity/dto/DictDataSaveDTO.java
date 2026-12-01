package com.eighteenChen.ManagementEntity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class DictDataSaveDTO {
    private Long id;
    @NotBlank(message = "字典类型不能为空")
    @Size(max = 100, message = "字典类型不能超过100个字符")
    private String type;
    @NotBlank(message = "字典标签不能为空")
    @Size(max = 100, message = "字典标签不能超过100个字符")
    private String label;
    @NotBlank(message = "字典值不能为空")
    @Size(max = 100, message = "字典值不能超过100个字符")
    private String value;
    @Min(value = 0, message = "父节点ID不能为负数")
    private Long parentId;
    @NotNull(message = "显示顺序不能为空")
    @Min(value = 0, message = "显示顺序不能为负数")
    private Integer orderNum;
    @Size(max = 100, message = "样式类名不能超过100个字符")
    private String cssClass;
    @Pattern(regexp = "^(|primary|success|warning|danger|info)$", message = "标签颜色类型不正确")
    private String listClass;
    @Pattern(regexp = "^[YN]$", message = "默认选项只能是Y或N")
    private String isDefault;
    @Min(value = 0, message = "状态只能是0或1")
    @Max(value = 1, message = "状态只能是0或1")
    private Integer status;
    @Size(max = 500, message = "备注不能超过500个字符")
    private String remark;
    private Long version;
}
