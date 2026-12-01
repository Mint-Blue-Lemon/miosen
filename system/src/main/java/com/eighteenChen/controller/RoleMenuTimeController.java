package com.eighteenChen.controller;

import com.eighteenChen.UserEntity.Menu;
import com.eighteenChen.UserEntity.Role;
import com.eighteenChen.UserEntity.RoleMenuTime;
import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.mapper.RoleMapper;
import com.eighteenChen.mapper.RoleMenuMapper;
import com.eighteenChen.mapper.RoleMenuTimeMapper;
import com.eighteenChen.service.IMenuService;
import com.eighteenChen.service.IMenuAccessService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 角色菜单限时授权控制器
 */
@Tag(name = "角色菜单授权")
@RestController
@RequestMapping("/roleMenuTime")
public class RoleMenuTimeController {

    @Resource
    private RoleMenuTimeMapper roleMenuTimeMapper;

    @Resource
    private RoleMenuMapper roleMenuMapper;

    @Resource
    private RoleMapper roleMapper;

    @Resource
    private IMenuService menuService;

    @Resource
    private IMenuAccessService menuAccessService;

    @Resource
    private TenantProperties tenantProperties;

    /**
     * 查询角色的限时授权菜单
     */
    @Operation(summary = "查询角色限时授权菜单")
    @GetMapping("/{roleId}")
    public Result getByRoleId(@PathVariable Long roleId) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            return Result.success(new ArrayList<>());
        }
        List<RoleMenuTime> entries = roleMenuTimeMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<RoleMenuTime>()
                        .eq(RoleMenuTime::getRoleId, roleId));
        return Result.success(filterAssignableEntries(entries, role));
    }

    /**
     * 查询角色的菜单基线（来自 sys_role_menu）
     */
    @Operation(summary = "查询角色菜单基线")
    @GetMapping("/{roleId}/baseline")
    public Result getBaselineByRoleId(@PathVariable Long roleId) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            return Result.success(new ArrayList<>());
        }
        List<Integer> menuIds = roleMenuMapper.selectByRoleId(roleId.intValue());
        List<Integer> accessibleIds = new ArrayList<>();
        for (Integer menuId : menuIds == null ? List.<Integer>of() : menuIds) {
            Menu menu = menuService.getById(menuId);
            if (menu != null && canAssignMenu(role, menu)) {
                accessibleIds.add(menuId);
            }
        }
        return Result.success(accessibleIds);
    }

    /**
     * 保存角色菜单限时授权（批量）
     */
    @Operation(summary = "保存角色菜单限时授权")
    @PostMapping("/{roleId}")
    @OperationLog(title = "角色菜单授权", businessType = "UPDATE")
    public Result save(@PathVariable Long roleId, @RequestBody List<RoleMenuTime> roleMenuTimes) {
        Role role = roleMapper.selectById(roleId);
        if (role == null || role.getFlag() == null) {
            throw new ValidationException("角色不存在或角色标识为空");
        }
        ensureRoleMenuMutable(role);
        List<RoleMenuTime> requested = roleMenuTimes == null ? List.of() : roleMenuTimes;
        List<RoleMenuTime> validated = new ArrayList<>();
        for (RoleMenuTime rmt : requested) {
            if (rmt == null || rmt.getMenuId() == null) {
                throw new ValidationException("限时授权菜单不能为空");
            }
            Menu menu = menuService.getById(rmt.getMenuId());
            if (menu == null) {
                throw new ValidationException("菜单不存在: " + rmt.getMenuId());
            }
            if (!canAssignMenu(role, menu)) {
                throw new ForbiddenException("当前操作员不能为该角色分配此菜单");
            }
            if (rmt.getStartTime() != null && rmt.getEndTime() != null
                    && rmt.getStartTime().after(rmt.getEndTime())) {
                throw new ValidationException("授权开始时间不能晚于结束时间");
            }
            rmt.setRoleId(roleId);
            if (rmt.getCreateTime() == null) {
                rmt.setCreateTime(new java.util.Date());
            }
            validated.add(rmt);
        }
        // 全量校验通过后再替换，避免非法请求清空已有授权。
        roleMenuTimeMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<RoleMenuTime>()
                .eq(RoleMenuTime::getRoleId, roleId));
        for (RoleMenuTime rmt : validated) {
            roleMenuTimeMapper.insert(rmt);
        }
        return Result.success();
    }

    private List<RoleMenuTime> filterAssignableEntries(List<RoleMenuTime> entries, Role role) {
        List<RoleMenuTime> result = new ArrayList<>();
        if (entries == null) {
            return result;
        }
        for (RoleMenuTime entry : entries) {
            if (entry == null || entry.getMenuId() == null) {
                continue;
            }
            Menu menu = menuService.getById(entry.getMenuId());
            if (menu != null && canAssignMenu(role, menu)) {
                result.add(entry);
            }
        }
        return result;
    }

    /**
     * 删除角色菜单限时授权
     */
    @Operation(summary = "删除角色菜单限时授权")
    @DeleteMapping("/{id}")
    @OperationLog(title = "角色菜单授权", businessType = "DELETE")
    public Result delete(@PathVariable Long id) {
        RoleMenuTime entry = roleMenuTimeMapper.selectById(id);
        if (entry != null) {
            ensureRoleMenuMutable(roleMapper.selectById(entry.getRoleId()));
        }
        return Result.success(roleMenuTimeMapper.deleteById(id));
    }

    private void ensureRoleMenuMutable(Role role) {
        if (role != null
                && tenantProperties.isEnabled()
                && role.getTenantId() != null
                && role.getTenantId() > 0
                && "ROLE_TENANT_ADMIN".equals(role.getFlag())) {
            throw new ForbiddenException("企业管理员菜单由框架初始化，不能手工修改");
        }
    }

    private boolean canAssignMenu(Role role, Menu menu) {
        LoginUser operator = SecurityUtils.getCheckUser();
        return menuAccessService != null && role != null
                && menuAccessService.canAssignMenu(menu, role.getTenantId(), operator);
    }
}
