package com.eighteenChen.UserEntity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 角色-部门关联实体（数据权限）
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_role_dept")
public class RoleDept extends BaseEntity<RoleDept> {

    /** 角色ID */
    private Long roleId;

    /** 部门ID */
    private Long deptId;
}
