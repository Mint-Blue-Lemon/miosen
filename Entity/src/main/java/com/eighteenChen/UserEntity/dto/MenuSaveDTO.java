package com.eighteenChen.UserEntity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MenuSaveDTO {
    private Integer id;
    @NotBlank(message = "菜单名称不能为空")
    private String name;
    private String path;
    private String icon;
    private String description;
    private Integer pid;
    private String pagePath;
    private String sortNum;
    private String menuType;
    private String buttonType;
    private String perms;
    private Integer visible;
    private Integer status;
    private Integer isFrame;
    private Integer isCache;
    private Integer alwaysShow;
    private Long version;
}
