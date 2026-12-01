package com.eighteenChen.controller;

import com.eighteenChen.LoginUser;
import com.eighteenChen.UserEntity.Menu;
import com.eighteenChen.UserEntity.User;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.UserEntity.UserMenu;
import com.eighteenChen.UserEntity.dto.UserMenuSaveDTO;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.IUserMenuService;
import com.eighteenChen.service.IUserService;
import com.eighteenChen.service.IMenuAccessService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eighteenChen.UserEntity.RoleMenuTime;
import com.eighteenChen.mapper.RoleMenuMapper;
import com.eighteenChen.mapper.RoleMenuTimeMapper;
import com.eighteenChen.mapper.UserRoleMapper;
import com.eighteenChen.service.IMenuService;
import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 用户菜单额外授权控制器
 */
@Tag(name = "用户菜单管理")
@RestController
@RequestMapping("/userMenu")
public class UserMenuController {

    @Resource
    private IUserMenuService userMenuService;

    @Resource
    private IUserService userService;

    @Resource
    private UserRoleMapper userRoleMapper;

    @Resource
    private RoleMenuMapper roleMenuMapper;

    @Resource
    private RoleMenuTimeMapper roleMenuTimeMapper;

    @Resource
    private IMenuService menuService;

    @Resource
    private IMenuAccessService menuAccessService;

    /**
     * 查询用户的额外菜单授权
     */
    @Operation(summary = "查询用户菜单授权")
    @GetMapping("/{userId}")
    public Result getByUserId(@PathVariable Long userId) {
        User target = requireTargetUser(userId);
        return Result.success(filterUserMenus(userMenuService.findByUserId(userId), target));
    }

    /**
     * 查询用户的角色菜单基线（sys_role_menu ∪ sys_role_menu_time 有效条目）
     * 优先级：sys_role_menu > sys_role_menu_time > sys_user_menu
     */
    @Operation(summary = "查询用户角色菜单基线")
    @GetMapping("/{userId}/role-menus")
    public Result getRoleMenusByUserId(@PathVariable Long userId) {
        User target = requireTargetUser(userId);
        List<Long> roleIds = userRoleMapper.selectRoleIdsByUserId(userId);
        Set<Integer> menuIds = new HashSet<>();
        Date now = new Date();
        for (Long roleId : roleIds) {
            // 1. sys_role_menu 永久基线
            List<Integer> ids = roleMenuMapper.selectByRoleId(roleId.intValue());
            if (ids != null) {
                for (Integer menuId : ids) {
                    Menu menu = menuService.getById(menuId);
                    if (isMenuVisibleToTarget(menu, target)) {
                        menuIds.add(menuId);
                    }
                }
            }
            // 2. sys_role_menu_time 有效条目（已生效且未过期），排除已在 sys_role_menu 中的
            List<RoleMenuTime> timeEntries = roleMenuTimeMapper.selectList(
                    new LambdaQueryWrapper<RoleMenuTime>()
                            .eq(RoleMenuTime::getRoleId, roleId)
                            .and(w -> w.isNull(RoleMenuTime::getStartTime)
                                    .or()
                                    .le(RoleMenuTime::getStartTime, now))
                            .and(w -> w.isNull(RoleMenuTime::getEndTime)
                                    .or()
                                    .ge(RoleMenuTime::getEndTime, now)));
            for (RoleMenuTime rmt : timeEntries) {
                int mid = rmt.getMenuId().intValue();
                // 只有 sys_role_menu 中没有的才加入（优先级：sys_role_menu > sys_role_menu_time）
                Menu menu = menuService.getById(mid);
                if (!menuIds.contains(mid) && isMenuVisibleToTarget(menu, target)) {
                    menuIds.add(mid);
                }
            }
        }
        return Result.success(new ArrayList<>(menuIds));
    }

    /**
     * 查询用户的有效额外菜单授权
     */
    @Operation(summary = "查询用户有效菜单授权")
    @GetMapping("/{userId}/valid")
    public Result getValidByUserId(@PathVariable Long userId) {
        User target = requireTargetUser(userId);
        return Result.success(filterUserMenus(userMenuService.findValidByUserId(userId), target));
    }

    /**
     * 保存用户菜单授权（批量）
     */
    @Operation(summary = "保存用户菜单授权")
    @PostMapping("/{userId}")
    @OperationLog(title = "用户菜单授权", businessType = "UPDATE")
    public Result save(@PathVariable Long userId, @RequestBody List<UserMenuSaveDTO> userMenus) {
        User target = requireTargetUser(userId);
        Set<Integer> currentMaxMenus = getMaxMenuIdsForTarget(target);
        List<UserMenuSaveDTO> requested = userMenus == null ? List.of() : userMenus;
        for (UserMenuSaveDTO item : requested) {
            if (item == null || item.getMenuId() == null) {
                throw new ValidationException("菜单ID不能为空");
            }
            Menu menu = menuService.getById(item.getMenuId());
            if (menu == null) {
                throw new ValidationException("菜单不存在: " + item.getMenuId());
            }
            if (!isMenuVisibleToTarget(menu, target)) {
                throw new ValidationException("目标用户不能授权平台维护菜单");
            }
            if (!currentMaxMenus.contains(item.getMenuId().intValue())) {
                throw new ValidationException(Constants.CODE_603, "不能授予超出当前用户权限范围的菜单: " + item.getMenuId());
            }
            String authorizationType = item.getAuthorizationType();
            if (!"ADD".equalsIgnoreCase(authorizationType) && !"REMOVE".equalsIgnoreCase(authorizationType)) {
                throw new ValidationException("授权类型只能是 ADD 或 REMOVE");
            }
            if (item.getStartTime() != null && item.getEndTime() != null
                    && item.getStartTime().after(item.getEndTime())) {
                throw new ValidationException("授权开始时间不能晚于结束时间");
            }
        }
        List<UserMenu> entities = requested.stream().map(item -> {
            UserMenu userMenu = BeanConvert.to(UserMenuSaveDTO.class, UserMenu.class, item);
            userMenu.setUserId(userId);
            return userMenu;
        }).toList();
        userMenuService.saveBatch(userId, entities);
        return Result.success();
    }

    /**
     * 删除用户菜单授权
     */
    @Operation(summary = "删除用户菜单授权")
    @DeleteMapping("/{id}")
    @OperationLog(title = "用户菜单授权", businessType = "DELETE")
    public Result delete(@PathVariable Long id) {
        UserMenu entry = id == null ? null : userMenuService.getById(id);
        if (entry == null) {
            throw new ValidationException(Constants.CODE_602, "用户菜单授权不存在");
        }
        // 与授权保存同一条边界：只能操作自己有权管理的用户，避免按 ID 直接删除他人授权。
        requireTargetUser(entry.getUserId());
        return Result.success(userMenuService.removeById(id));
    }

    private User requireTargetUser(Long userId) {
        if (userId == null) {
            throw new ValidationException("用户ID不能为空");
        }
        User target = userService.getAccessibleUser(userId);
        if (target == null) {
            throw new ValidationException("用户不存在或无权访问");
        }
        return target;
    }

    private List<String> getRoleFlags(User user) {
        List<String> flags = userRoleMapper.selectRoleFlagsByUserId(user.getId());
        if ((flags == null || flags.isEmpty()) && user.getRole() != null) {
            return List.of(user.getRole());
        }
        return flags == null ? List.of() : flags;
    }

    private boolean isMenuVisibleToTarget(Menu menu, User target) {
        LoginUser operator = SecurityUtils.getCheckUser();
        return menuAccessService != null && target != null
                && menuAccessService.canAssignMenu(menu, target.getTenantId(), operator);
    }

    private List<UserMenu> filterUserMenus(List<UserMenu> entries, User target) {
        List<UserMenu> result = new ArrayList<>();
        if (entries == null) {
            return result;
        }
        for (UserMenu entry : entries) {
            if (entry == null || entry.getMenuId() == null) {
                continue;
            }
            Menu menu = menuService.getById(entry.getMenuId());
            if (isMenuVisibleToTarget(menu, target)) {
                result.add(entry);
            }
        }
        return result;
    }

    private Set<Integer> getMaxMenuIdsForTarget(User target) {
        LoginUser operator = SecurityUtils.getCheckUser();
        if (operator == null || target == null || menuAccessService == null) {
            return Set.of();
        }
        return collectMenuIds(menuAccessService.getAssignableMenuTree(
                operator, target.getTenantId()));
    }

    private Set<Integer> collectMenuIds(List<Menu> menus) {
        Set<Integer> result = new HashSet<>();
        collectMenuIds(menus, result);
        return result;
    }

    private void collectMenuIds(List<Menu> menus, Set<Integer> result) {
        if (menus == null) {
            return;
        }
        for (Menu menu : menus) {
            if (menu == null) {
                continue;
            }
            if (menu.getId() != null) {
                result.add(menu.getId());
            }
            collectMenuIds(menu.getChildren(), result);
        }
    }

}
