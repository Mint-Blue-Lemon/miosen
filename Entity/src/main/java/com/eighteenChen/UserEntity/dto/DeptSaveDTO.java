package com.eighteenChen.UserEntity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class DeptSaveDTO {
    private Long id;
    private Long parentId;
    private String ancestors;
    @NotBlank(message = "部门名称不能为空")
    private String name;
    private String deptCode;
    private String deptType;
    private Integer orderNum;
    private String leader;
    private String phone;
    private String email;
    private String description;
    private Integer status;
    private Long version;
}
