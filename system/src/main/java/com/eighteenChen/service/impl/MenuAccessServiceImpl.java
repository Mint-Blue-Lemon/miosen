package com.eighteenChen.service.impl;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eighteenChen.LoginUser;
import com.eighteenChen.UserEntity.Menu;
import com.eighteenChen.UserEntity.Role;
import com.eighteenChen.UserEntity.RoleMenuTime;
import com.eighteenChen.UserEntity.Tenant;
import com.eighteenChen.UserEntity.UserMenu;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import com.eighteenChen.framework.security.access.DataScopeAccess;
import com.eighteenChen.mapper.MenuMapper;
import com.eighteenChen.mapper.RoleMapper;
import com.eighteenChen.mapper.RoleMenuMapper;
import com.eighteenChen.mapper.RoleMenuTimeMapper;
import com.eighteenChen.mapper.TenantMapper;
import com.eighteenChen.mapper.UserMenuMapper;
import com.eighteenChen.service.IMenuAccessService;
import com.eighteenChen.service.IMenuService;
import com.eighteenChen.service.MenuCacheInvalidator;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 菜单权限边界实现。
 *
 * 平台统一维护菜单；租户的角色授权仅在租户菜单目录内生效。
 */
@Service
public class MenuAccessServiceImpl implements IMenuAccessService {

    private static final String ACCESS_CACHE_PREFIX = "cache:menu:effective:";

    private final MenuMapper menuMapper;
    private final IMenuService menuService;
    private final RoleMapper roleMapper;
    private final RoleMenuMapper roleMenuMapper;
    private final RoleMenuTimeMapper roleMenuTimeMapper;
    private final UserMenuMapper userMenuMapper;
    private final TenantMapper tenantMapper;
    private final TenantProperties tenantProperties;
    private final MenuCacheInvalidator menuCacheInvalidator;
    private final RedisUtils redisUtils;

    public MenuAccessServiceImpl(MenuMapper menuMapper,
                                 IMenuService menuService,
                                 RoleMapper roleMapper,
                                 RoleMenuMapper roleMenuMapper,
                                 RoleMenuTimeMapper roleMenuTimeMapper,
                                 UserMenuMapper userMenuMapper,
                                 TenantMapper tenantMapper,
                                 TenantProperties tenantProperties,
                                 MenuCacheInvalidator menuCacheInvalidator,
                                 RedisUtils redisUtils) {
        this.menuMapper = menuMapper;
        this.menuService = menuService;
        this.roleMapper = roleMapper;
        this.roleMenuMapper = roleMenuMapper;
        this.roleMenuTimeMapper = roleMenuTimeMapper;
        this.userMenuMapper = userMenuMapper;
        this.tenantMapper = tenantMapper;
        this.tenantProperties = tenantProperties;
        this.menuCacheInvalidator = menuCacheInvalidator;
        this.redisUtils = redisUtils;
    }

    @Override
    public Set<Integer> getEffectiveMenuIds(LoginUser user) {
        if (user == null) {
            return Set.of();
        }

        Set<Integer> allowedMenus;
        Long tenantId = user.getTenantId();
        if (tenantProperties.isEnabled() && tenantId != null && tenantId > 0) {
            allowedMenus = getEffectiveMenuIdsForTenant(tenantId);
        } else {
            allowedMenus = getAllEnabledMenuIds();
        }
        if (allowedMenus.isEmpty()) {
            return Set.of();
        }

        Set<Integer> result = getRoleMenuIds(user);
        if (result.isEmpty()) {
            return Set.of();
        }
        result.retainAll(allowedMenus);

        Date now = new Date();
        for (Long roleId : getUserRoleIds(user)) {
         List<RoleMenuTime> timeMenus = roleMenuTimeMapper.selectList(
                 new LambdaQueryWrapperX<RoleMenuTime>()
                         .eq(RoleMenuTime::getRoleId, roleId)
                         .eqIfPresent(RoleMenuTime::getTenantId, user.getTenantId()));
            for (RoleMenuTime item : timeMenus) {
                if (item == null || item.getMenuId() == null || !isInTimeWindow(item.getStartTime(), item.getEndTime(), now)) {
                    continue;
                }
                Integer menuId = item.getMenuId().intValue();
                if (allowedMenus.contains(menuId)) {
                    result.add(menuId);
                }
            }
        }

        Set<Integer> removed = new HashSet<>();
        for (UserMenu item : userMenuMapper.selectValidByUserId(user.getId(), now)) {
            if (item == null || item.getMenuId() == null) {
                continue;
            }
            Integer menuId = item.getMenuId().intValue();
            if ("REMOVE".equalsIgnoreCase(item.getAuthorizationType())) {
                removed.add(menuId);
            } else if ("ADD".equalsIgnoreCase(item.getAuthorizationType()) && allowedMenus.contains(menuId)) {
                result.add(menuId);
            }
        }
        result.removeAll(removed);
        return addParents(result, getEnabledMenuMap());
    }

    @Override
    public Set<Integer> getEffectiveMenuIdsForTenant(Long tenantId) {
        if (tenantId == null || tenantId <= 0) {
            return Set.of();
        }

        long menuVersion = menuCacheInvalidator.ensureVersion();
        String cacheKey = ACCESS_CACHE_PREFIX + menuVersion + ":tenant:" + tenantId;
        String cached = redisUtils.get(cacheKey);
        if (StrUtil.isNotBlank(cached)) {
            try {
                return new LinkedHashSet<>(JSON.parseArray(cached, Integer.class));
            } catch (Exception ignored) {
                redisUtils.delete(cacheKey);
            }
        }

        Set<Integer> result = calculateTenantMenuIds(tenantId);
        redisUtils.setEx(cacheKey, JSONObject.toJSONString(result), 5, TimeUnit.MINUTES);
        return result;
    }

    @Override
    public boolean isMenuAccessible(Menu menu, LoginUser user) {
        return menu != null && isEnabled(menu) && getEffectiveMenuIds(user).contains(menu.getId());
    }

    @Override
    public List<Menu> getAssignableMenuTree(LoginUser operator, Long targetTenantId) {
        return filterTree(menuService.findMenus(""),
                getAssignableMenuIds(operator, targetTenantId));
    }

    @Override
    public boolean canAssignMenu(Menu menu, Long targetTenantId, LoginUser operator) {
        if (menu == null || menu.getId() == null || operator == null || !isEnabled(menu)) {
            return false;
        }
        return getAssignableMenuIds(operator, targetTenantId).contains(menu.getId());
    }

    private Set<Integer> getAssignableMenuIds(LoginUser operator, Long targetTenantId) {
        if (operator == null) {
            return Set.of();
        }

        Set<Integer> result;
        if (tenantProperties.isEnabled() && targetTenantId != null && targetTenantId > 0) {
            Long operatorTenantId = operator.getTenantId();
            if (operatorTenantId != null && operatorTenantId > 0
                    && !Objects.equals(operatorTenantId, targetTenantId)
                    && !DataScopeAccess.canAccessAllTenantData(operator)) {
                return Set.of();
            }
            result = new LinkedHashSet<>(getEffectiveMenuIdsForTenant(targetTenantId));
        } else {
            result = getAllEnabledMenuIds();
        }

        // 是否有权调用分配接口由 sys_api -> sys_menu_api -> sys_menu 动态控制；
        // 可分配目录受目标租户目录约束，不能再与操作员个人菜单取交集，
        // 否则拥有分配按钮权限的角色也无法分配自己菜单树之外的菜单。
        return result;
    }

    private Set<Integer> calculateTenantMenuIds(Long tenantId) {
        Tenant tenant = TenantUtils.withoutTenantIsolation(() -> tenantMapper.selectById(tenantId));
        if (tenant == null || !Integer.valueOf(0).equals(tenant.getStatus()) || isExpired(tenant.getExpireTime())) {
            return Set.of();
        }
        if (tenantId.equals(tenantProperties.getDefaultTenantId())) {
            return getAllEnabledMenuIds();
        }
        Map<Integer, Menu> enabledMenus = getEnabledMenuMap();
        Set<Integer> result = new LinkedHashSet<>();
        for (Integer menuId : tenantProperties.getDefaultMenuIds()) {
            addMenuAndParents(menuId, enabledMenus, result);
        }
        return result;
    }

    private Set<Integer> getRoleMenuIds(LoginUser user) {
        Set<Integer> result = new LinkedHashSet<>();
        for (Long roleId : getUserRoleIds(user)) {
            List<Integer> menuIds = roleMenuMapper.selectByRoleId(roleId.intValue(),
                    tenantProperties.isEnabled() ? user.getTenantId() : null);
            if (menuIds != null) {
                result.addAll(menuIds);
            }
        }
        return result;
    }

    private Set<Long> getUserRoleIds(LoginUser user) {
        Set<Long> result = new LinkedHashSet<>();
        if (user.getRoleIds() != null) {
            result.addAll(user.getRoleIds().stream().filter(Objects::nonNull).toList());
        }
        if (user.getRoles() != null) {
            user.getRoles().stream().filter(Objects::nonNull).map(Role::getId)
                    .filter(Objects::nonNull).map(Integer::longValue).forEach(result::add);
        }
        if (!result.isEmpty() || user.getRoleFlags() == null) {
            return result;
        }
        for (String roleFlag : user.getRoleFlags()) {
            if (StrUtil.isBlank(roleFlag)) {
                continue;
            }
            List<Role> roles = roleMapper.selectList(new LambdaQueryWrapper<Role>()
                    .eq(Role::getFlag, roleFlag).eq(Role::getStatus, 0));
            roles.stream().filter(role -> !tenantProperties.isEnabled()
                            || Objects.equals(role.getTenantId(), user.getTenantId()))
                    .map(Role::getId).filter(Objects::nonNull).map(Integer::longValue).forEach(result::add);
        }
        return result;
    }

    private Set<Integer> addParents(Set<Integer> menuIds, Map<Integer, Menu> menuMap) {
        Set<Integer> result = new LinkedHashSet<>();
        for (Integer menuId : menuIds) {
            addMenuAndParents(menuId, menuMap, result);
        }
        return result;
    }

    private void addMenuAndParents(Integer menuId, Map<Integer, Menu> menuMap, Set<Integer> result) {
        if (menuId == null || !menuMap.containsKey(menuId)) {
            return;
        }
        result.add(menuId);
        Integer parentId = menuMap.get(menuId).getPid();
        Set<Integer> visited = new HashSet<>();
        while (parentId != null && parentId != 0 && visited.add(parentId)) {
            Menu parent = menuMap.get(parentId);
            if (parent == null) {
                return;
            }
            result.add(parentId);
            parentId = parent.getPid();
        }
    }

    private List<Menu> filterTree(List<Menu> source, Set<Integer> allowedIds) {
        List<Menu> result = new ArrayList<>();
        if (source == null || allowedIds == null || allowedIds.isEmpty()) {
            return result;
        }
        for (Menu menu : source) {
            if (menu == null) {
                continue;
            }
            List<Menu> children = filterTree(menu.getChildren(), allowedIds);
            if (!allowedIds.contains(menu.getId()) && children.isEmpty()) {
                continue;
            }
            Menu copy = copyMenu(menu);
            copy.setChildren(children);
            result.add(copy);
        }
        return result;
    }

    private Menu copyMenu(Menu source) {
        Menu copy = new Menu();
        copy.setId(source.getId());
        copy.setName(source.getName());
        copy.setPath(source.getPath());
        copy.setIcon(source.getIcon());
        copy.setDescription(source.getDescription());
        copy.setPid(source.getPid());
        copy.setPagePath(source.getPagePath());
        copy.setSortNum(source.getSortNum());
        copy.setMenuType(source.getMenuType());
        copy.setButtonType(source.getButtonType());
        copy.setPerms(source.getPerms());
        copy.setVisible(source.getVisible());
        copy.setStatus(source.getStatus());
        copy.setIsFrame(source.getIsFrame());
        copy.setIsCache(source.getIsCache());
        copy.setAlwaysShow(source.getAlwaysShow());
        return copy;
    }

    private Map<Integer, Menu> getEnabledMenuMap() {
        Map<Integer, Menu> result = new HashMap<>();
        for (Menu menu : menuMapper.selectList(new LambdaQueryWrapper<Menu>()
                .eq(Menu::getStatus, 0).eq(Menu::getIsDeleted, 0))) {
            if (menu != null && menu.getId() != null) {
                result.put(menu.getId(), menu);
            }
        }
        return result;
    }

    private Set<Integer> getAllEnabledMenuIds() {
        return new LinkedHashSet<>(getEnabledMenuMap().keySet());
    }

    private boolean isEnabled(Menu menu) {
        return (menu.getStatus() == null || menu.getStatus() == 0)
                && (menu.getIsDeleted() == null || menu.getIsDeleted() == 0);
    }

    private boolean isInTimeWindow(Date startTime, Date endTime, Date now) {
        return (startTime == null || !now.before(startTime))
                && (endTime == null || !now.after(endTime));
    }

    private boolean isExpired(Date expireTime) {
        return expireTime != null && expireTime.before(new Date());
    }
}
