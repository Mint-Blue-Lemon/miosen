package com.eighteenChen;

import com.eighteenChen.UserEntity.Menu;
import lombok.Data;

import java.util.List;

/**
 * 用户菜单和权限 VO
 */
@Data
public class UserMenuVO {

    /** 菜单树 */
    private List<Menu> menus;
}
