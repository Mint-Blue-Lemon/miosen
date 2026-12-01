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
@TableName("sys_role")
public class Role  extends BaseEntity<Role> {


    @TableId(value = "id", type = IdType.AUTO)
    private Integer id;


    private String name;


    private String description;


    private String flag;

    /** 父角色ID（0表示顶级） */
    private Long parentId;

    /** 祖级列表 */
    private String ancestors;

    /** 显示顺序 */
    private Integer orderNum;

    /** 归属部门ID */
    private Long deptId;

    /** 数据范围（1全部 2自定义 3本部门 4本部门及以下 5仅本人） */
    private Integer dataScope;

    /** 状态（0正常 1停用） */
    private Integer status;

    /** 子角色列表（非数据库字段） */
    @TableField(exist = false)
    private List<Role> children;

}
