package com.eighteenChen.UserEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 角色菜单限时授权实体
 */
@Data
@TableName("sys_role_menu_time")
public class RoleMenuTime extends BaseEntity<RoleMenuTime> {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 角色ID */
    private Long roleId;

    /** 菜单ID */
    private Long menuId;

    /** 授权开始时间 */
    private Date startTime;

    /** 授权结束时间 */
    private Date endTime;

    /** 创建时间 */
    private Date createTime;

    /** 创建者ID */
    private Long createBy;
}
