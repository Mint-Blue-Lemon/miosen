package com.eighteenChen.UserEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

/**
 * 用户菜单额外授权实体
 */
@Data
@TableName("sys_user_menu")
public class UserMenu extends BaseEntity<UserMenu> {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 菜单ID */
    private Long menuId;

    /** 授权开始时间 */
    private Date startTime;

    /** 授权结束时间 */
    private Date endTime;

    /** 授权类型（ADD=额外授权, REMOVE=排除角色菜单） */
    private String authorizationType;

    /** 备注 */
    private String remark;

    /** 创建时间 */
    private Date createTime;

    /** 创建者ID */
    private Long createBy;
}
