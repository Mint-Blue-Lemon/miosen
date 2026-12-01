package com.eighteenChen.UserEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;



import lombok.Getter;
import lombok.Setter;
import com.eighteenChen.BaseEntity;

import java.util.List;

/**
 * <p>
 *
 * </p>
 *
 * @author
 * @since
 */
@Getter
@Setter
@TableName("sys_menu")

public class Menu extends BaseEntity<Menu> {


    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;


    private String name;


    private String path;


    private String icon;


    private String description;

    @TableField(exist = false)
    private List<Menu> children;

    private Integer pid;

    private String pagePath;
    private String sortNum;

    /** 菜单类型（M目录 C菜单 F按钮） */
    private String menuType;

    /** 按钮类型（add/edit/delete/view/export等） */
    private String buttonType;

    /** 权限标识（如 system:user:list） */
    private String perms;

    /** 是否可见（0显示 1隐藏） */
    private Integer visible;

    /** 状态（0正常 1停用） */
    private Integer status;

    /** 是否外链（0是 1否） */
    private Integer isFrame;

    /** 是否缓存（0缓存 1不缓存） */
    private Integer isCache;

    /** 是否总是显示（1总是 0不是） */
    private Integer alwaysShow;


}
