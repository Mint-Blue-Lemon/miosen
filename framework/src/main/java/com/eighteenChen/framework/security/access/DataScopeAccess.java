package com.eighteenChen.framework.security.access;

import com.eighteenChen.LoginUser;
import com.eighteenChen.UserEntity.Role;

/**
 * 数据范围访问判断。
 *
 * <p>接口能否调用由 {@code sys_api -> sys_menu_api -> sys_menu} 决定；
 * 本类只负责判断已经获准调用接口的用户是否可跨租户读取或操作数据。这样角色标识
 * 只是业务展示字段，不会成为权限旁路。</p>
 */
public final class DataScopeAccess {

    private static final int ALL_DATA_SCOPE = 1;

    private DataScopeAccess() {
    }

    /**
     * 是否具有全部数据范围。
     *
     * <p>缺少角色明细时按最小权限处理，防止网关或 Redis 登录态不完整时意外扩大
     * 跨租户访问范围。</p>
     */
    public static boolean canAccessAllTenantData(LoginUser user) {
        return user != null
                && user.getRoles() != null
                && user.getRoles().stream()
                .filter(java.util.Objects::nonNull)
                .map(Role::getDataScope)
                .anyMatch(scope -> Integer.valueOf(ALL_DATA_SCOPE).equals(scope));
    }
}
