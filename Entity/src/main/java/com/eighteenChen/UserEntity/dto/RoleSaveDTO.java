package com.eighteenChen.UserEntity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RoleSaveDTO {
    private Integer id;
    @NotBlank(message = "角色名称不能为空")
    private String name;
    private String description;
    @NotBlank(message = "角色标识不能为空")
    private String flag;
    private Long parentId;
    private String ancestors;
    private Integer orderNum;
    private Long deptId;
    private Integer dataScope;
    private Integer status;
    private Long version;
}
