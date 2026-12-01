package com.eighteenChen.service;

import com.eighteenChen.LoginUser;
import com.eighteenChen.UserEntity.Menu;

import java.util.List;
import java.util.Set;

/**
 * 统一计算平台和租户的有效菜单权限。
 */
public interface IMenuAccessService {

    Set<Integer> getEffectiveMenuIds(LoginUser user);

    Set<Integer> getEffectiveMenuIdsForTenant(Long tenantId);

    boolean isMenuAccessible(Menu menu, LoginUser user);

    /**
     * 获取当前操作员针对目标主体可以分配的菜单树。
     *
     * @param operator 当前操作员
     * @param targetTenantId 目标主体所属租户；平台主体可为 null
     */
    List<Menu> getAssignableMenuTree(LoginUser operator, Long targetTenantId);

    /**
     * 校验操作员是否可以把指定菜单分配给目标主体。
     */
    boolean canAssignMenu(Menu menu, Long targetTenantId, LoginUser operator);

}
