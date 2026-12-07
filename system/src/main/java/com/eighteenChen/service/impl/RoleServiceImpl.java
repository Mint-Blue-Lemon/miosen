package com.eighteenChen.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.UserEntity.dto.RoleSaveDTO;
import com.eighteenChen.UserEntity.query.RoleQueryVO;
import com.eighteenChen.framework.common.pojo.PageResult;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.UserEntity.Menu;
import com.eighteenChen.UserEntity.Role;
import com.eighteenChen.UserEntity.RoleMenu;
import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.security.access.DataScopeAccess;
import com.eighteenChen.service.IMenuAccessService;
import com.eighteenChen.mapper.RoleMapper;
import com.eighteenChen.mapper.RoleMenuMapper;
import com.eighteenChen.service.IMenuService;
import com.eighteenChen.service.IRoleService;
import com.eighteenChen.service.MenuCacheInvalidator;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author
 * @since
 */
@Service
public class RoleServiceImpl extends ServiceImpl<RoleMapper, Role> implements IRoleService {

    private final RoleMenuMapper roleMenuMapper;
    private final IMenuService menuService;
    private final RoleMapper roleMapper;
    private final MenuCacheInvalidator menuCacheInvalidator;
    private final TenantProperties tenantProperties;
    private final IMenuAccessService menuAccessService;
    /** 并发创建角色防重预留（遇先查后写的 TOCTOU 竞态） */
    @Autowired
    private com.eighteenChen.framework.common.redis.BizUniqueGuard bizUniqueGuard;

    @Autowired
    public RoleServiceImpl(RoleMenuMapper roleMenuMapper, IMenuService menuService,
                           RoleMapper roleMapper, MenuCacheInvalidator menuCacheInvalidator,
                           TenantProperties tenantProperties, IMenuAccessService menuAccessService) {
        this.roleMenuMapper = roleMenuMapper;
        this.menuService = menuService;
        this.roleMapper = roleMapper;
        this.menuCacheInvalidator = menuCacheInvalidator;
        this.tenantProperties = tenantProperties;
        this.menuAccessService = menuAccessService;
    }

    /** 保留给已有单元测试和旧模块调用方的构造方式。 */
    public RoleServiceImpl(RoleMenuMapper roleMenuMapper, IMenuService menuService,
                           RoleMapper roleMapper, MenuCacheInvalidator menuCacheInvalidator) {
        this(roleMenuMapper, menuService, roleMapper, menuCacheInvalidator,
                new TenantProperties(), null);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void setRoleMenu(Integer roleId, List<Integer> menuIds, Boolean linkage) {
        Role role = roleMapper.selectById(roleId);
        if (role == null || StrUtil.isBlank(role.getFlag())) {
            throw new ValidationException("角色不存在或角色标识为空");
        }
        ensureRoleMenuMutable(role);
        assertRoleTenantScope(role);
        assertRoleWritable(role);
        List<Integer> requestedIds = menuIds == null ? List.of() : menuIds;
        boolean withLinkage = Boolean.TRUE.equals(linkage);
        Set<Integer> validatedIds = new LinkedHashSet<>();

        // 必须先完成全量校验，再删除旧授权，避免非法请求把已有权限清空。
        for (Integer menuId : requestedIds) {
            if (menuId == null) {
                throw new ValidationException("菜单ID不能为空");
            }
            Menu menu = menuService.getById(menuId);
            if (menu == null) {
                throw new ValidationException("菜单不存在: " + menuId);
            }
            validateAssignableMenu(role, menu);
            validatedIds.add(menu.getId());

            if (withLinkage) {
                Integer parentId = menu.getPid();
                while (parentId != null && parentId != 0) {
                    Menu parent = menuService.getById(parentId);
                    if (parent == null) {
                        throw new ValidationException("菜单上级不存在: " + parentId);
                    }
                    validateAssignableMenu(role, parent);
                    validatedIds.add(parent.getId());
                    parentId = parent.getPid();
                }
            }
        }

        roleMenuMapper.deleteByRoleId(roleId,
                role.getTenantId() == null ? null : role.getTenantId().longValue());
        for (Integer menuId : validatedIds) {
            RoleMenu roleMenu = new RoleMenu();
            roleMenu.setRoleId(roleId);
            roleMenu.setMenuId(menuId);
            roleMenu.setTenantId(role.getTenantId() == null ? null : role.getTenantId().longValue());
            roleMenuMapper.insert(roleMenu);
        }

        // 关系写入完成后再推进版本，避免并发读取在事务尚未完成时缓存旧权限。
        menuCacheInvalidator.invalidateRoleMenusAfterCommit(role.getTenantId(), role.getId().longValue());

    }

    private void validateAssignableMenu(Role role, Menu menu) {
        LoginUser operator = SecurityUtils.getCheckUser();
        if (operator == null || menuAccessService == null
                || !menuAccessService.canAssignMenu(menu, role.getTenantId(), operator)) {
            throw new ForbiddenException("当前登录态无权分配菜单");
        }
    }

    @Override
    public List<Integer> getRoleMenu(Integer roleId) {
        Role role = roleMapper.selectById(roleId);
        if (role == null) {
            return List.of();
        }
        List<Integer> menuIds = roleMenuMapper.selectByRoleId(roleId,
                role.getTenantId() == null ? null : role.getTenantId().longValue());
        if (menuIds == null || menuIds.isEmpty()) {
            return List.of();
        }
        return menuService.listByIds(menuIds).stream()
                .filter(menu -> canViewRoleMenu(role, menu))
                .map(Menu::getId)
                .collect(Collectors.toList());
    }

    private boolean canViewRoleMenu(Role role, Menu menu) {
        if (menu == null || menuAccessService == null) {
            return false;
        }
        LoginUser operator = SecurityUtils.getCheckUser();
        if (operator == null) {
            return false;
        }
        return menuAccessService.canAssignMenu(menu, role.getTenantId(), operator);
    }

    @Override
    public List<Role> findRoleTree() {
        // 一次查询加载全部角色，避免递归查询造成 N+1 问题。
        List<Role> allRoles = list();

        // 构建 parentId -> children 映射，便于快速查找子角色。
        Map<Long, List<Role>> childrenMap = allRoles.stream()
                .filter(r -> r.getParentId() != null)
                .collect(Collectors.groupingBy(Role::getParentId));

        // 找出所有顶级角色（parentId为null或0）
        List<Role> rootRoles = allRoles.stream()
                .filter(r -> r.getParentId() == null || r.getParentId() == 0)
                .sorted(Comparator.comparingInt(r -> r.getOrderNum() != null ? r.getOrderNum() : 0))
                .collect(Collectors.toList());

        // 递归构建子树（从内存map中查找，不再访问数据库）
        rootRoles.forEach(r -> buildChildren(r, childrenMap));
        return rootRoles;
    }

    private void buildChildren(Role parent, Map<Long, List<Role>> childrenMap) {
        List<Role> children = childrenMap.getOrDefault(parent.getId(), new ArrayList<>()).stream()
                .sorted(Comparator.comparingInt(r -> r.getOrderNum() != null ? r.getOrderNum() : 0))
                .collect(Collectors.toList());
        parent.setChildren(children);
        children.forEach(r -> buildChildren(r, childrenMap));
    }

    @Override
    public boolean saveOrUpdateRole(RoleSaveDTO request) {
        if (request == null) {
            throw new ValidationException("角色信息不能为空");
        }
        String name = StrUtil.trim(request.getName());
        if (StrUtil.isBlank(name)) {
            throw new ValidationException("角色名称不能为空");
        }
        String flag = StrUtil.trim(request.getFlag());
        if (StrUtil.isBlank(flag)) {
            throw new ValidationException("角色标识不能为空");
        }
        // 角色标识会被写入 JWT 权限与缓存 key，必须是 ROLE_ 前缀的大写标识。
        if (!flag.matches("^ROLE_[A-Z0-9_]{1,56}$")) {
            throw new ValidationException("角色标识只能由大写字母、数字和下划线组成，且必须以 ROLE_ 开头");
        }
        request.setName(name);
        request.setFlag(flag);
        if (request.getId() == null) {
            // 新增角色时先占位，防止并发提交落多条同标识角色
            bizUniqueGuard.reserve("role:create", flag, 15,
                    "该角色标识正在创建中，请勿重复提交，请稍后重试");
        }
        Role duplicated = getOne(new LambdaQueryWrapper<Role>().eq(Role::getFlag, flag).ne(Role::getIsDeleted, 1).last("limit 1"), false);
        if (duplicated != null && (request.getId() == null || !duplicated.getId().equals(request.getId()))) {
            throw new ValidationException("角色标识已存在：" + flag);
        }
        Role existing = request.getId() == null ? null : roleMapper.selectById(request.getId());
        if (request.getId() != null && existing == null) {
            throw new ValidationException("角色不存在或已删除");
        }
        if (isManagedDefaultRole(existing)
                || "ROLE_TENANT_ADMIN".equalsIgnoreCase(StrUtil.trim(request.getFlag()))) {
            throw new ForbiddenException("企业管理员是系统预置角色，不能手工修改");
        }
        assertRoleWritable(existing);
        assertRoleTenantScope(existing);
        assertReservedFlagNotSelfAssigned(flag, existing);
        assertDataScopeAssignable(request.getDataScope());
        Role role = BeanConvert.to(RoleSaveDTO.class, Role.class, request);
        fillVersion(role);
        boolean saved = existing == null ? save(role) : updateById(role);
        if (!saved) throw new ValidationException("角色已被修改或删除，请刷新后重试");
        return true;
    }

    @Override
    public boolean removeById(Serializable id) {
        ensureRoleRemovable(id);
        if (!super.removeById(id)) {
            throw new ValidationException(Constants.CODE_602, "角色已被删除，请刷新后重试");
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeByIds(Collection<?> ids) {
        if (CollUtil.isEmpty(ids)) {
            throw new ValidationException(Constants.CODE_700, "请选择要删除的角色");
        }
        Set<?> uniqueIds = new LinkedHashSet<>(ids);
        for (Object id : uniqueIds) {
            ensureRoleRemovable(id instanceof Serializable serializable ? serializable : null);
        }
        if (roleMapper.deleteByIds(uniqueIds) != uniqueIds.size()) {
            throw new ValidationException(Constants.CODE_602, "部分角色已被删除，请刷新后重试");
        }
        return true;
    }

    private void ensureRoleRemovable(Serializable id) {
        if (id == null) {
            throw new ValidationException(Constants.CODE_700, "角色 ID 不能为空");
        }
        Role role = roleMapper.selectById(id);
        if (role == null) {
            throw new ValidationException(Constants.CODE_602, "角色不存在或无权操作，请刷新后重试");
        }
        assertRoleTenantScope(role);
        if (isManagedDefaultRole(role)) {
            throw new ForbiddenException("企业管理员是系统预置角色，不能删除");
        }
        if (isBuiltinPlatformRole(role)) {
            throw new ForbiddenException("系统内置角色不允许删除");
        }
        if (roleMapper.countUsersByRoleId(role.getId().longValue()) > 0) {
            throw new ValidationException(Constants.CODE_603, "该角色已分配给用户，请先解除用户关联再删除");
        }
    }

    /** 平台内置角色：超管与租户管理员，删除会导致无人可管理平台。 */
    private boolean isBuiltinPlatformRole(Role role) {
        if (role == null || StrUtil.isBlank(role.getFlag())) {
            return false;
        }
        String flag = StrUtil.trim(role.getFlag());
        return "ROLE_ADMIN".equalsIgnoreCase(flag) || "ROLE_TENANT_ADMIN".equalsIgnoreCase(flag);
    }

    private void ensureRoleMenuMutable(Role role) {
        if (isManagedDefaultRole(role)) {
            throw new ForbiddenException("企业管理员菜单由框架初始化，不能手工修改");
        }
    }

    /**
     * 非平台管理员不得修改平台级角色。
     *
     * <p>超管角色（ROLE_ADMIN 等）或 dataScope=1 的角色决定了谁能读全平台数据，
     * 允许企业管理员改写等于垂直越权。</p>
     */
    private void assertRoleWritable(Role existing) {
        if (existing == null) {
            return;
        }
        LoginUser operator = SecurityUtils.getCheckUser();
        if (operator == null || DataScopeAccess.canAccessAllTenantData(operator)) {
            return;
        }
        if (isBuiltinPlatformRole(existing) || Integer.valueOf(1).equals(existing.getDataScope())) {
            throw new ForbiddenException("平台管理员角色只能由平台维护");
        }
    }

    /** 非平台管理员只能维护本租户的角色，避免跨租户改写他人角色。 */
    private void assertRoleTenantScope(Role role) {
        if (role == null || role.getTenantId() == null) {
            return;
        }
        LoginUser operator = SecurityUtils.getCheckUser();
        if (operator == null || DataScopeAccess.canAccessAllTenantData(operator)) {
            return;
        }
        Long operatorTenantId = operator.getTenantId();
        if (operatorTenantId != null && !operatorTenantId.equals(role.getTenantId())) {
            throw new ForbiddenException("无权操作其他租户的角色");
        }

    }
    /** 非平台管理员不能把角色设为「全部数据」范围（dataScope=1 表示全平台数据）。 */
    private void assertDataScopeAssignable(Integer dataScope) {
        if (dataScope == null) {
            return;
        }
        // 先做范围校验：平台管理员也不允许写入超出 1..5 的非法值
        if (dataScope < 1 || dataScope > 5) {
            throw new ValidationException("数据范围取值不合法：" + dataScope);
        }
        LoginUser operator = SecurityUtils.getCheckUser();
        if (DataScopeAccess.canAccessAllTenantData(operator)) {
            return;
        }
        if (Integer.valueOf(1).equals(dataScope)) {
            throw new ForbiddenException("仅平台管理员可以设置「全部数据」范围");
        }
    }

    /** 非平台管理员不允许把角色标识写成平台保留值，避免伪装成平台角色 */
    private void assertReservedFlagNotSelfAssigned(String flag, Role existing) {
        String target = StrUtil.trim(flag);
        if (existing != null && target != null && target.equalsIgnoreCase(StrUtil.trim(existing.getFlag()))) {
            return;
        }
        LoginUser operator = SecurityUtils.getCheckUser();
        if (operator == null || DataScopeAccess.canAccessAllTenantData(operator)) {
            return;
        }
        if (isReservedPlatformFlag(target)) {
            throw new ForbiddenException("平台保留角色标识只能由平台维护");
        }
    }

    private boolean isReservedPlatformFlag(String flag) {
        if (StrUtil.isBlank(flag)) {
            return false;
        }
        String normalized = StrUtil.trim(flag).toUpperCase(java.util.Locale.ROOT);
        return normalized.equals("ROLE_ADMIN")
                || normalized.equals("ROLE_TENANT_ADMIN")
                || normalized.startsWith("ROLE_ADMIN_")
                || normalized.startsWith("ROLE_SUPER")
                || normalized.startsWith("ROLE_PLATFORM")
                || normalized.startsWith("ROLE_SYSTEM");
    }
    private boolean isManagedDefaultRole(Role role) {
        return role != null
                && "ROLE_TENANT_ADMIN".equals(role.getFlag())
                && tenantProperties.isEnabled()
                && role.getTenantId() != null
                && role.getTenantId() > 0;
    }

    @Override
    public PageResult<Role> pageRole(RoleQueryVO query) {
        return roleMapper.selectPage(query);
    }

    private void fillVersion(Role role) {
        if (role.getVersion() == null && role.getId() != null) {
            Role db = getById(role.getId());
            if (db != null) {
                role.setVersion(db.getVersion());
            }
        }
    }

}
