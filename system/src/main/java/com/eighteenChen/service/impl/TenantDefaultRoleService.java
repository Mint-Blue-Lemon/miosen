package com.eighteenChen.service.impl;

import com.eighteenChen.UserEntity.Role;
import com.eighteenChen.UserEntity.Tenant;
import com.eighteenChen.framework.common.exception.ServiceException;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.mapper.RoleMapper;
import com.eighteenChen.mapper.RoleMenuMapper;
import com.eighteenChen.service.MenuCacheInvalidator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 在创建租户时初始化独立的管理员角色和基础组织管理菜单。
 */
@Service
public class TenantDefaultRoleService {

    public static final String DEFAULT_ROLE_FLAG = "ROLE_TENANT_ADMIN";

    private final RoleMapper roleMapper;
    private final RoleMenuMapper roleMenuMapper;
    private final TenantProperties tenantProperties;
    private final MenuCacheInvalidator menuCacheInvalidator;

    public TenantDefaultRoleService(RoleMapper roleMapper,
                                    RoleMenuMapper roleMenuMapper,
                                    TenantProperties tenantProperties,
                                    MenuCacheInvalidator menuCacheInvalidator) {
        this.roleMapper = roleMapper;
        this.roleMenuMapper = roleMenuMapper;
        this.tenantProperties = tenantProperties;
        this.menuCacheInvalidator = menuCacheInvalidator;
    }

    @Transactional(rollbackFor = Exception.class)
    public Role initializeTenant(Tenant tenant) {
        if (tenant == null || tenant.getId() == null || tenant.getId() <= 0) {
            throw new ServiceException("租户创建后才能初始化默认角色");
        }
        Role role = ensureDefaultRole(tenant.getId());
        initializeRoleMenus(role);
        return role;
    }

    private Role ensureDefaultRole(Long tenantId) {
        return TenantUtils.withoutTenantIsolation(() -> {
            Role existing = roleMapper.selectByTenantIdAndFlag(tenantId, DEFAULT_ROLE_FLAG);
            if (existing != null) {
                return existing;
            }
            Role role = new Role();
            role.setTenantId(tenantId);
            role.setName("企业管理员");
            role.setDescription("企业内部用户、角色和部门管理");
            role.setFlag(DEFAULT_ROLE_FLAG);
            role.setParentId(0L);
            role.setAncestors("0");
            role.setOrderNum(10);
            // 企业管理员按“本部门及以下”收敛数据：注册/邀请流程会给企业管理员绑定
            // 租户根部门（createRootDepartment），范围天然覆盖整个企业。
            // 不能改成 1：数据范围 1 在框架里表示“平台全部数据”，会让企业管理员
            // 跨租户读取（越权）。
            role.setDataScope(4);
            role.setStatus(0);
            role.setVersion(0L);
            role.setIsDeleted(0);
            roleMapper.insert(role);
            return role;
        });
    }

    private void initializeRoleMenus(Role role) {
        if (role == null || role.getId() == null) {
            return;
        }
        TenantUtils.withoutTenantIsolation(() -> {
            roleMenuMapper.deleteByRoleId(role.getId(), role.getTenantId());
            for (Integer menuId : tenantProperties.getDefaultMenuIds()) {
                com.eighteenChen.UserEntity.RoleMenu roleMenu = new com.eighteenChen.UserEntity.RoleMenu();
                roleMenu.setRoleId(role.getId());
                roleMenu.setMenuId(menuId);
                roleMenu.setTenantId(role.getTenantId());
                roleMenuMapper.insert(roleMenu);
            }
            menuCacheInvalidator.invalidateRoleMenusAfterCommit(role.getTenantId(), role.getId().longValue());
            return null;
        });
    }
}
