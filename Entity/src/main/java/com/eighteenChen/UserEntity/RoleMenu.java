package com.eighteenChen.UserEntity;

import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

@TableName("sys_role_menu")
@Data
@EqualsAndHashCode(callSuper = true)
public class RoleMenu extends BaseEntity<RoleMenu> {

    private Integer roleId;
    private Integer menuId;

}
