package com.eighteenChen.UserEntity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 用户-角色关联实体
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user_role")
public class UserRole extends BaseEntity<UserRole> {

    /** 用户ID */
    private Long userId;

    /** 角色ID */
    private Long roleId;
}
