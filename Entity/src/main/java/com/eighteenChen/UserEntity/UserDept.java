package com.eighteenChen.UserEntity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

import java.io.Serializable;

/**
 * 用户-部门关联实体
 */
@Data
@TableName("sys_user_dept")
public class UserDept extends BaseEntity<UserDept> {

    private static final long serialVersionUID = 1L;

    /** 用户ID */
    private Long userId;

    /** 部门ID */
    private Long deptId;
}
