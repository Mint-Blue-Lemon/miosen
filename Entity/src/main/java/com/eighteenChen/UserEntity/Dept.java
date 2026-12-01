package com.eighteenChen.UserEntity;

import com.baomidou.mybatisplus.annotation.*;
import com.eighteenChen.BaseEntity;
import lombok.Data;

import java.util.List;

/**
 * 部门实体
 */
@Data
@TableName("sys_dept")
public class Dept extends BaseEntity<Dept> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 父部门ID（0表示顶级） */
    private Long parentId;

    /** 祖级列表（如 0,100,101） */
    private String ancestors;

    /** 部门名称 */
    private String name;

    /** 部门编码 */
    private String deptCode;

    /** 部门类型（company/dept/team，从字典读取） */
    private String deptType;

    /** 显示顺序 */
    private Integer orderNum;

    /** 负责人 */
    private String leader;

    /** 联系电话 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 部门描述 */
    private String description;

    /** 状态（0正常 1停用） */
    private Integer status;

    /** 子部门列表（非数据库字段） */
    @TableField(exist = false)
    private List<Dept> children;
}
