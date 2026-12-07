package com.eighteenChen.service.impl;

import com.eighteenChen.framework.common.util.BeanConvert;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.*;
import com.eighteenChen.framework.common.exception.*;
import com.eighteenChen.framework.common.exception.UserException;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.redis.LoginUserSessionCodec;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.util.crypto.PasswordHelper;
import com.eighteenChen.framework.common.util.time.TokenTimeUtil;
import com.eighteenChen.framework.common.util.StringUtils;
import com.eighteenChen.framework.common.util.UsernameBloomFilter;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import lombok.extern.slf4j.Slf4j;
import com.eighteenChen.framework.feign.client.EmailControllerClient;
import com.eighteenChen.framework.feign.client.GetTokenClient;
import com.eighteenChen.framework.feign.client.AliyunCodeControllerClient;
import com.eighteenChen.LogEntity.LoginLog;
import com.eighteenChen.UserEntity.Dept;
import com.eighteenChen.UserEntity.Menu;
import com.eighteenChen.UserEntity.Role;
import com.eighteenChen.UserEntity.Tenant;
import com.eighteenChen.UserEntity.User;
import com.eighteenChen.UserEntity.UserDept;
import com.eighteenChen.UserEntity.UserMenu;
import com.eighteenChen.UserEntity.RoleMenuTime;
import com.eighteenChen.UserEntity.UserRole;
import com.eighteenChen.UserEntity.dto.UserDTO;
import com.eighteenChen.UserEntity.dto.UserProfileUpdateDTO;
import com.eighteenChen.UserEntity.dto.UserUpdateDTO;
import com.eighteenChen.UserEntity.query.UserQueryVO;
import com.eighteenChen.framework.web.aspect.DeviceAspect;
import com.eighteenChen.framework.web.aspect.IpAspect;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.security.access.DataScopeAccess;
import com.eighteenChen.mapper.*;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.TokenResponse;
import com.eighteenChen.service.IMenuService;
import com.eighteenChen.service.IMenuAccessService;
import com.eighteenChen.service.ITenantService;
import com.eighteenChen.service.IUserMenuService;
import com.eighteenChen.service.IUserService;
import com.eighteenChen.service.LoginLogService;
import com.eighteenChen.service.MenuCacheInvalidator;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import jakarta.annotation.PostConstruct;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.regex.Pattern;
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
@Slf4j
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements IUserService {

    private final UserMapper userMapper;
    private final RoleMapper roleMapper;
    private final RoleMenuMapper roleMenuMapper;
    private final RoleMenuTimeMapper roleMenuTimeMapper;
    private final UserRoleMapper userRoleMapper;
    private final UserDeptMapper userDeptMapper;
    private final DeptMapper deptMapper;
    private final IMenuService menuService;
    private final IUserMenuService userMenuService;
    private final GetTokenClient getTokenClient;
    private final RedisUtils redisUtils;
    private final AliyunCodeControllerClient aliyunCodeControllerClient;
    private final EmailControllerClient emailControllerClient;
    private final LoginLogService loginLogService;
    private final UsernameBloomFilter usernameBloomFilter;
    private final ITenantService tenantService;
    private final TenantProperties tenantProperties;
    private final MenuCacheInvalidator menuCacheInvalidator;
    private final IMenuAccessService menuAccessService;
    /** 并发创建防重预留（避免同名账号在并发下重复入库） */
    @Autowired
    private com.eighteenChen.framework.common.redis.BizUniqueGuard bizUniqueGuard;

    @Autowired
    public UserServiceImpl(UserMapper userMapper, RoleMapper roleMapper, RoleMenuMapper roleMenuMapper,
                          RoleMenuTimeMapper roleMenuTimeMapper, UserRoleMapper userRoleMapper, UserDeptMapper userDeptMapper,
                          DeptMapper deptMapper,
                          IMenuService menuService, IUserMenuService userMenuService, GetTokenClient getTokenClient, RedisUtils redisUtils,
                          AliyunCodeControllerClient aliyunCodeControllerClient,
                          EmailControllerClient emailControllerClient, LoginLogService loginLogService,
                           UsernameBloomFilter usernameBloomFilter, ITenantService tenantService,
                           TenantProperties tenantProperties, MenuCacheInvalidator menuCacheInvalidator,
                           IMenuAccessService menuAccessService) {
        this.userMapper = userMapper;
        this.roleMapper = roleMapper;
        this.roleMenuMapper = roleMenuMapper;
        this.roleMenuTimeMapper = roleMenuTimeMapper;
        this.userRoleMapper = userRoleMapper;
        this.userDeptMapper = userDeptMapper;
        this.deptMapper = deptMapper;
        this.menuService = menuService;
        this.userMenuService = userMenuService;
        this.getTokenClient = getTokenClient;
        this.redisUtils = redisUtils;
        this.aliyunCodeControllerClient = aliyunCodeControllerClient;
        this.emailControllerClient = emailControllerClient;
        this.loginLogService = loginLogService;
        this.usernameBloomFilter = usernameBloomFilter;
        this.tenantService = tenantService;
        this.tenantProperties = tenantProperties;
        this.menuCacheInvalidator = menuCacheInvalidator;
        this.menuAccessService = menuAccessService;
    }

    /** 保留给已有单元测试和旧模块调用方的构造方式。 */
    public UserServiceImpl(UserMapper userMapper, RoleMapper roleMapper, RoleMenuMapper roleMenuMapper,
                           RoleMenuTimeMapper roleMenuTimeMapper, UserRoleMapper userRoleMapper,
                           UserDeptMapper userDeptMapper, DeptMapper deptMapper,
                           IMenuService menuService, IUserMenuService userMenuService,
                           GetTokenClient getTokenClient, RedisUtils redisUtils,
                           AliyunCodeControllerClient aliyunCodeControllerClient,
                           EmailControllerClient emailControllerClient, LoginLogService loginLogService,
                           UsernameBloomFilter usernameBloomFilter, ITenantService tenantService,
                           TenantProperties tenantProperties, MenuCacheInvalidator menuCacheInvalidator) {
        this(userMapper, roleMapper, roleMenuMapper, roleMenuTimeMapper, userRoleMapper,
                 userDeptMapper, deptMapper, menuService, userMenuService, getTokenClient, redisUtils,
                 aliyunCodeControllerClient, emailControllerClient, loginLogService, usernameBloomFilter,
                 tenantService, tenantProperties, menuCacheInvalidator, null);
    }

    @PostConstruct
    public void initBloomFilter() {
        try {
            List<String> usernames = TenantUtils.withoutTenantIsolation(this::list).stream()
                    .map(User::getUsername)
                    .filter(StrUtil::isNotBlank)
                    .collect(Collectors.toList());
            usernameBloomFilter.init(usernames);
        } catch (Exception e) {
            log.error("初始化用户名布隆过滤器失败", e);
        }
    }

    @Override
    public LoginVO login(LoginUser loginUser) {
        if (tenantProperties.isEnabled()) {
            if (StrUtil.isBlank(loginUser.getTenantCode())) {
                throw new ValidationException(Constants.CODE_600, "请输入企业编码");
            }
            // 公开登录根据企业编码解析租户，不能信任客户端提交的租户 ID。
            loginUser.setTenantId(null);
        }
        assertLoginNotLocked(loginUser.getUsername());
        User one = getUserInfo(loginUser);
        clearLoginFailure(loginUser.getUsername());
        return withTenantContext(loginUser.getTenantId(), () -> completePasswordLogin(loginUser, one));
    }

    private LoginVO completePasswordLogin(LoginUser loginUser, User one) {
        if (one != null) {
            LoginLog oneLog = loginLogService.getOneLog(loginUser.getUsername(), loginUser.getIp());

            //登录日志操作
            if(oneLog!=null){
                //判断设备是否验证通过
                if(oneLog.getPower().equals(1)){
                    //如果不是后台管理登录就新增
                    if(!oneLog.getPlatform().equals("后台管理系统")){
                        LoginLog loginLog=new LoginLog();
                        loginLog.setUsername(loginUser.getUsername());
                        loginLog.setIp(loginUser.getIp());
                        loginLog.setPlatform("后台管理系统");
                        loginLog.setDevice(loginUser.getDevice());
                        loginLog.setModificationTime(DateUtil.now());
                        loginLog.setPower(1);
                        loginLogService.saveOrUpdateLog(loginLog);
                    }
                    //是后台登录数据数据就更新
                    else {
                        String today = DateUtil.now();
                        oneLog.setModificationTime(today);
                        loginLogService.saveOrUpdateLog(oneLog);
                    }

                }
                else if(StrUtil.isNotEmpty(loginUser.getCode())){
                    String getCode="";
                    if (loginUser.getCodeType().equals(1)) {
                        getCode = aliyunCodeControllerClient.GetPhoneCode(one.getPhone(), loginUser.getCode());
                    }else if (loginUser.getCodeType().equals(2)) {
                        getCode = emailControllerClient.GetPhoneCode(loginUser.getUsername(),one.getEmail(),loginUser.getCode());
                    }
                    if(getCode.equals("true")) {
                        String today = DateUtil.now();
                        oneLog.setModificationTime(today);
                        oneLog.setPower(1);
                        loginLogService.saveOrUpdate(oneLog);
                    }
                    else {
                        //重复操作
                        throw new ServiceException(Constants.CODE_1000,getCode);
                    }
                }
                else {
                    String phone = StringUtils.maskPhone(one.getPhone());
                    String email = StringUtils.maskEmail(one.getEmail());
                    UserForgotPass userForgotPass = new UserForgotPass();
                    userForgotPass.setUsername(one.getUsername());
                    userForgotPass.setEmail(one.getEmail());
                    userForgotPass.setPhone(StrUtil.isEmpty(one.getPhone())?"":one.getPhone());
                    redisUtils.setEx(RedisKeys.userLoginValidate(IpAspect.getIp()), JSONObject.toJSONString(userForgotPass),30,TimeUnit.MINUTES);
                    throw new UserException(Constants.CODE_1002,"新设备登录需要验证", JSONObject.of("phone",phone,"email",email,"id",one.getId()));
                }
            }
             else {
                 //找不到就新增日志，首次登录直接标记为已验证
                LoginLog loginLog=new LoginLog();
                loginLog.setUsername(loginUser.getUsername());
                loginLog.setIp(loginUser.getIp());
                loginLog.setPlatform("后台管理系统");
                loginLog.setDevice(loginUser.getDevice());
                loginLog.setModificationTime(DateUtil.now());
                loginLog.setPower(1);
                loginLogService.saveOrUpdateLog(loginLog);



            }
            BeanConvert.copy(User.class, LoginUser.class, one, loginUser, java.util.Set.of("password"));

            // 仅在多租户模式下保留租户信息，非租户模式签发的登录态不携带租户上下文。
            if (tenantProperties.isEnabled() && loginUser.getTenantId() != null && loginUser.getTenantId() > 0) {
                Tenant tenant = tenantService.getById(loginUser.getTenantId());
                if (tenant != null) {
                    loginUser.setTenantName(tenant.getName());
                }
            } else if (!tenantProperties.isEnabled()) {
                loginUser.setTenantId(null);
                loginUser.setTenantName(null);
            }

            // 查询用户的角色列表（支持多角色）
            Long userTenantId = tenantProperties.isEnabled() ? normalizeTenantId(one.getTenantId()) : null;
            List<Long> roleIds = userRoleMapper.selectRoleIdsByUserId(one.getId(), userTenantId);
            List<Role> userRoles = new ArrayList<>();
            if (CollUtil.isNotEmpty(roleIds)) {
                userRoles = roleMapper.selectAssignedRoles(roleIds);
            }
            // 兼容旧的单角色字段
            if (CollUtil.isEmpty(userRoles) && StrUtil.isNotBlank(one.getRole())) {
                Role singleRole = roleMapper.selectOne(
                    new LambdaQueryWrapper<Role>().eq(Role::getFlag, one.getRole())
                            .eq(Role::getIsDeleted, 0)
                            .last("LIMIT 1"));
                if (singleRole != null) {
                    userRoles.add(singleRole);
                    roleIds.add(Long.valueOf(singleRole.getId()));
                }
            }
            loginUser.setRoles(userRoles);
            loginUser.setRoleIds(roleIds);

            // 设置角色标识列表（前端 v-hasRole 指令需要字符串数组）
            List<String> roleFlags = userRoles.stream()
                    .map(Role::getFlag)
                    .filter(StrUtil::isNotBlank)
                    .collect(Collectors.toList());
            loginUser.setRoleFlags(roleFlags);
            // 兼容旧的单角色字段
            if (StrUtil.isBlank(one.getRole()) && CollUtil.isNotEmpty(roleFlags)) {
                loginUser.setRole(roleFlags.get(0));
            }

            // 在服务间签发令牌前写入部门上下文，避免认证服务先缓存一个没有部门范围的 LoginUser。
            List<Long> deptIds = userDeptMapper.selectDeptIdsByUserId(one.getId(), userTenantId);
            loginUser.setDeptIds(deptIds);

            // 角色和租户信息完整后再签发 token，确保 claims 与当前登录态一致
            String username = loginUser.getUsername();
            Result<?> tokenResult = getTokenClient.login(loginUser);
            loginUser.setUsername(username);

            if (tokenResult == null || tokenResult.getCode() == null) {
                throw new ExternalServiceException("认证服务", "获取Token失败：返回结果为空");
            }
            if (!Constants.CODE_200.equals(tokenResult.getCode())) {
                throw new ServiceException(tokenResult.getCode(), tokenResult.getMsg());
            }
            if (tokenResult.getData() == null) {
                throw new ExternalServiceException("认证服务", "获取Token失败：返回数据为空");
            }

            TokenResponse tokenResponse = JSON.parseObject(
                    JSON.toJSONString(tokenResult.getData()), TokenResponse.class);
            if (tokenResponse == null || tokenResponse.getAccessToken() == null) {
                throw new ExternalServiceException("认证服务", "Token解析失败");
            }
            loginUser.setToken(tokenResponse.getAccessToken());
            loginUser.getParams().put("refreshToken", tokenResponse.getRefreshToken());
            loginUser.getParams().put("expiresIn", tokenResponse.getExpiresIn());

            // 在读取角色菜单前固定本次登录使用的全局版本，避免迁移后的旧缓存继续生效。
            long menuCacheVersion = menuCacheInvalidator.ensureVersion();

            // 设置用户的菜单列表（合并所有角色的菜单 + 用户额外授权，带双重检查锁）
            Set<Integer> effectiveMenuIds = menuAccessService == null
                    ? null
                    : menuAccessService.getEffectiveMenuIds(loginUser);
            List<Menu> allMenus = new ArrayList<>();
            Set<Integer> addedMenuIds = new HashSet<>();
            Map<String, Long> menuVersions = new HashMap<>();
            for (Role role : userRoles) {
                List<Menu> roleMenus = getCachedRoleMenus(role);
                for (Menu menu : roleMenus) {
                    if (!addedMenuIds.contains(menu.getId())) {
                        allMenus.add(menu);
                        addedMenuIds.add(menu.getId());
                    }
                }
                // 记录当前角色的菜单版本快照
                String roleCacheKey = roleCacheKey(role);
                String versionStr = redisUtils.get(RedisKeys.roleMenuVersion(roleCacheKey));
                menuVersions.put(roleCacheKey, versionStr != null ? Long.parseLong(versionStr) : 0L);
            }

            // 应用角色限时授权（sys_role_menu_time）
            // 优先级：sys_role_menu > sys_role_menu_time > sys_user_menu
            // 如果菜单已在 sys_role_menu 中，则忽略 sys_role_menu_time 中的同菜单条目
            for (Role role : userRoles) {
                List<RoleMenuTime> roleMenuTimes = roleMenuTimeMapper.selectList(
                        new LambdaQueryWrapperX<RoleMenuTime>()
                                .eq(RoleMenuTime::getRoleId, role.getId())
                                .eqIfPresent(RoleMenuTime::getTenantId, userTenantId));
                java.util.Date now = new java.util.Date();
                for (RoleMenuTime rmt : roleMenuTimes) {
                    if (addedMenuIds.contains(rmt.getMenuId().intValue())) {
                        continue;
                    }
                    boolean inTimeWindow = (rmt.getStartTime() == null || !now.before(rmt.getStartTime()))
                            && (rmt.getEndTime() == null || !now.after(rmt.getEndTime()));
                    if (!inTimeWindow) {
                        continue;
                    }
                    Menu menu = menuService.getById(rmt.getMenuId());
                    if (menu != null && isMenuAllowed(menu, effectiveMenuIds)) {
                        allMenus.add(menu);
                        addedMenuIds.add(menu.getId());
                    }
                }
            }

            // 应用用户额外授权（sys_user_menu）
            List<UserMenu> userMenus = userMenuService.findValidByUserId(one.getId());
            Set<Integer> removeIds = new HashSet<>();
            for (UserMenu um : userMenus) {
                if ("REMOVE".equals(um.getAuthorizationType())) {
                    removeIds.add(um.getMenuId().intValue());
                }
            }
            // 移除被排除的角色菜单
            allMenus.removeIf(menu -> removeIds.contains(menu.getId()));
            // 添加额外授权的菜单
            java.util.Date now = new java.util.Date();
            for (UserMenu um : userMenus) {
                if (!"ADD".equals(um.getAuthorizationType())) {
                    continue;
                }
                if (addedMenuIds.contains(um.getMenuId().intValue())) {
                    continue;
                }
                boolean inTimeWindow = (um.getStartTime() == null || !now.before(um.getStartTime()))
                        && (um.getEndTime() == null || !now.after(um.getEndTime()));
                if (!inTimeWindow) {
                    continue;
                }
                Menu menu = menuService.getById(um.getMenuId());
                if (menu != null && isMenuAllowed(menu, effectiveMenuIds)) {
                    allMenus.add(menu);
                    addedMenuIds.add(menu.getId());
                }
            }

            // 登录时一次性计算有效菜单边界，缓存的是已过滤结果。
            loginUser.setMenus(filterAccessibleMenus(allMenus, effectiveMenuIds));
            loginUser.setMenuVersions(menuVersions);
            loginUser.setMenuCacheVersion(menuCacheVersion);
            // 清除密码后再序列化到 Redis（避免密码哈希泄露）
            loginUser.setPassword(null);
            redisUtils.setEx(RedisKeys.user(loginUser.getId()), LoginUserSessionCodec.encode(loginUser),
                    TokenTimeUtil.getRefreshTokenMillisecondsTime(), TimeUnit.MILLISECONDS);

            // 构建轻量级 LoginVO 返回给前端（只含基本信息 + token）
            LoginVO loginVO = new LoginVO();
            loginVO.setId(loginUser.getId());
            loginVO.setUsername(loginUser.getUsername());
            loginVO.setNickname(loginUser.getNickname());
            loginVO.setAvatarUrl(loginUser.getAvatarUrl());
            loginVO.setToken(loginUser.getToken());
            loginVO.setRefreshToken(tokenResponse.getRefreshToken());
            loginVO.setExpiresIn(tokenResponse.getExpiresIn());
            return loginVO;
        } else {
            throw new ValidationException(Constants.CODE_600, "用户名或密码错误");
        }
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePassword(UserPasswordDTO userPasswordDTO) {
        if (userPasswordDTO == null) {
            throw new ValidationException(Constants.CODE_700, "密码参数不能为空");
        }
        LoginUser operator = requireCurrentUser();
        // 同一入口承载两种语义：
        // 1) 管理员重置指定用户密码：带 id 且不是本人，只校验新密码，目标账号权限由 assertManageableUser 兜底；
        // 2) 本人修改密码：必须校验旧密码，旧密码只判空不校验长度，避免用户输错时被误导成“长度不足”。
        Long targetId = userPasswordDTO.getId();
        boolean adminReset = targetId != null
                && !String.valueOf(targetId).equals(String.valueOf(operator.getId()));
        if (adminReset) {
            String adminNewPassword = StrUtil.isNotBlank(userPasswordDTO.getNewPassword())
                    ? userPasswordDTO.getNewPassword() : userPasswordDTO.getPassword();
            requireRawPassword(adminNewPassword, "新密码");
            User target = findAccessibleUser(targetId, operator);
            if (target == null) {
                throw new ValidationException(Constants.CODE_602, "用户不存在或无权访问");
            }
            assertManageableUser(target, operator);
            updatePasswordInTenant(target, adminNewPassword);
            return;
        }
        String oldPassword = StrUtil.isNotBlank(userPasswordDTO.getOldPassword())
                ? userPasswordDTO.getOldPassword() : userPasswordDTO.getPassword();
        String newPassword = StrUtil.isNotBlank(userPasswordDTO.getNewPassword())
                ? userPasswordDTO.getNewPassword() : null;
        if (StrUtil.isBlank(oldPassword)) {
            throw new ValidationException(Constants.CODE_700, "请输入旧密码");
        }
        requireRawPassword(newPassword, "新密码");

        User user = findAccessibleUser(operator.getId(), operator);
        if (user == null || !PasswordHelper.checkPassword(oldPassword, user.getPassword())) {
            throw new ValidationException(Constants.CODE_600, "旧密码错误");
        }
        updatePasswordInTenant(user, newPassword);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long userId, String newPassword) {
        LoginUser operator = requireCurrentUser();
        requireRawPassword(newPassword, "新密码");

        User user = findAccessibleUser(userId, operator);
        assertManageableUser(user, operator);
        if (user == null) {
            throw new ValidationException(Constants.CODE_602, "用户不存在或无权访问");
        }
        updatePasswordInTenant(user, newPassword);
    }

    private void updatePasswordInTenant(User user, String rawPassword) {
        Long tenantId = tenantProperties.isEnabled() ? normalizeTenantId(user.getTenantId()) : null;
        if (tenantProperties.isEnabled() && tenantId == null) {
            throw new ValidationException(Constants.CODE_600, "用户缺少租户信息");
        }
        withTenantContext(tenantId, () -> {
            User update = new User();
            update.setId(user.getId());
            update.setTenantId(tenantId);
            update.setPassword(PasswordHelper.hashPassword(rawPassword));
            update.setVersion(user.getVersion());
            if (!updateById(update)) {
                throw new ServiceException(Constants.CODE_409, "用户信息已被修改，请刷新后重试");
            }
            redisUtils.delete(RedisKeys.user(user.getId()));
            return null;
        });
    }

    private void requireRawPassword(String password, String fieldName) {
        if (StrUtil.isBlank(password) || password.trim().length() < 6) {
            throw new ValidationException(Constants.CODE_704, fieldName + "长度不能少于6位");
        }
    }

    @Override
    public Page<UserDTO> findPage(UserQueryVO query) {
        LoginUser operator = SecurityUtils.getCheckUser();
        boolean canAccessAllTenantData = DataScopeAccess.canAccessAllTenantData(operator);
        // 只有可跨租户访问的平台管理员才能按 tenantId 过滤；普通用户传入的 tenantId 一律忽略，
        // 否则可以借分页参数探测其他租户的用户数据。
        Long tenantFilter = canAccessAllTenantData ? query.getTenantId() : null;
        Supplier<Page<UserDTO>> pageSupplier = () -> {
            LambdaQueryWrapperX<User> wrapper = new LambdaQueryWrapperX<User>()
                    .eqIfPresent(User::getTenantId, tenantFilter)
                    .likeIfPresent(User::getUsername, query.getUsername())
                    .likeIfPresent(User::getNickname, query.getNickname())
                    .likeIfPresent(User::getPhone, query.getPhone())
                    .likeIfPresent(User::getEmail, query.getEmail())
                    .likeIfPresent(User::getAddress, query.getAddress())
                    .orderByDesc(User::getId);
            applyDepartmentFilter(wrapper, query.getDeptId());
            Page<User> page = userMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
            Page<UserDTO> dtoPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
            dtoPage.setRecords(page.getRecords().stream().map(this::toUserDTO).collect(Collectors.toList()));
            return dtoPage;
        };
        return tenantProperties.isEnabled() && canAccessAllTenantData
                ? TenantUtils.withoutTenantIsolation(pageSupplier)
                : pageSupplier.get();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveManagedUser(UserUpdateDTO request) {
        if (request == null) {
            throw new ValidationException(Constants.CODE_700, "用户参数不能为空");
        }

        LoginUser operator = requireCurrentUser();
        boolean canAccessAllTenantData = DataScopeAccess.canAccessAllTenantData(operator);
        if (request.getId() == null) {
            Long tenantId = resolveCreateTenantId(operator, request.getTenantId(), canAccessAllTenantData);
            Role role = resolveManagedRole(request.getRole(), tenantId);
            User user = buildManagedUser(request, null, tenantId, role, true);
            return withTenantContext(tenantId, () -> {
                // 先做存量校验（能直接报“账号已存在”），再用占位缓存拦并发重复提交，避免正常的重复创建被误报成频繁提交。
                assertUsernameAvailable(user.getUsername(), null);
                bizUniqueGuard.reserve("user:create",
                        tenantId + ":" + StrUtil.trim(user.getUsername()).toLowerCase(Locale.ROOT),
                        15, "该账号正在创建中，请勿重复提交，请稍后重试");
                if (!save(user)) {
                    throw new ServiceException(Constants.CODE_500, "用户创建失败");
                }
                bindManagedRole(user.getId(), role);
                bindManagedDept(user.getId(), request.getDeptId(), tenantId);
                usernameBloomFilter.put(user.getUsername());
                return true;
            });
        }

        User existing = findAccessibleUser(request.getId(), operator);
        assertManageableUser(existing, operator);
        if (existing == null) {
            throw new ValidationException(Constants.CODE_602, "用户不存在或无权访问");
        }
        Long targetTenantId = resolveUpdateTenantId(operator, existing, request.getTenantId(), canAccessAllTenantData);
        boolean roleSpecified = StrUtil.isNotBlank(request.getRole());
        Role role = roleSpecified ? resolveManagedRole(request.getRole(), targetTenantId) : null;
        User update = buildManagedUser(request, existing, targetTenantId, role, false);
        boolean tenantChanged = tenantProperties.isEnabled()
                && !Objects.equals(normalizeTenantId(existing.getTenantId()), targetTenantId);

        Supplier<Boolean> updateAction = () -> {
            assertUsernameAvailable(update.getUsername(), existing.getId());
            if (tenantChanged) {
                // 部门关联属于原租户，除非明确指定部门，否则不能跟随用户迁移到其他租户。
                TenantUtils.withoutTenantIsolation(() -> userDeptMapper.deleteByUserId(existing.getId()));
            }
            if (!updateById(update)) {
                throw new ServiceException(Constants.CODE_409, "用户信息已被修改，请刷新后重试");
            }
            if (role != null) {
                bindManagedRole(update.getId(), role);
            }
            if (request.getDeptId() != null) {
                bindManagedDept(update.getId(), request.getDeptId(), targetTenantId);
            }
            usernameBloomFilter.put(update.getUsername());
            redisUtils.delete(RedisKeys.user(update.getId()));
            return true;
        };
        return withTenantContext(targetTenantId,
                tenantChanged ? () -> TenantUtils.withoutTenantIsolation(updateAction) : updateAction);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int createImportedUsers(List<User> users, Long requestedTenantId) {
        if (users == null || users.isEmpty()) {
            throw new ValidationException(Constants.CODE_700, "导入文件中没有用户数据");
        }

        LoginUser operator = requireCurrentUser();
        boolean canAccessAllTenantData = DataScopeAccess.canAccessAllTenantData(operator);
        Long tenantId = resolveCreateTenantId(operator, requestedTenantId, canAccessAllTenantData);
        List<User> prepared = new ArrayList<>(users.size());
        Set<String> usernames = new HashSet<>();

        for (int index = 0; index < users.size(); index++) {
            User source = users.get(index);
            int rowNumber = index + 2;
            if (source == null || StrUtil.isBlank(source.getUsername())) {
                throw new ValidationException(Constants.CODE_700, "第" + rowNumber + "行用户账号不能为空");
            }
            String username = StrUtil.trim(source.getUsername());
            String usernameKey = username.toLowerCase(Locale.ROOT);
            if (!usernames.add(usernameKey)) {
                throw new ValidationException(Constants.CODE_601, "导入文件中存在重复用户账号：" + username);
            }

            Role role = resolveManagedRole(source.getRole(), tenantId);
            User target = new User();
            target.setTenantId(tenantId);
            target.setUsername(username);
            target.setPassword(normalizeImportedPassword(source.getPassword(), rowNumber));
            target.setNickname(StrUtil.isBlank(source.getNickname()) ? username : StrUtil.trim(source.getNickname()));
            target.setRole(role.getFlag());
            target.setEmail(trimToNull(source.getEmail()));
            target.setPhone(trimToNull(source.getPhone()));
            target.setAddress(trimToNull(source.getAddress()));
            target.setAvatarUrl(trimToNull(source.getAvatarUrl()));
            target.setBirthday(trimToNull(source.getBirthday()));
            target.setGender(trimToNull(source.getGender()));
            target.setTotalPoints(source.getTotalPoints());
            target.setIsRegister(source.getIsRegister() == null ? Boolean.TRUE : source.getIsRegister());
            prepared.add(target);
        }

        return withTenantContext(tenantId, () -> {
            for (User user : prepared) {
                // 批量导入同样占位，防止并发导入同名账号
                bizUniqueGuard.reserve("user:create",
                        tenantId + ":" + StrUtil.trim(user.getUsername()).toLowerCase(Locale.ROOT),
                        15, "该账号正在创建中，请勿重复提交，请稍后重试");
                assertUsernameAvailable(user.getUsername(), null);
            }
            if (!saveBatch(prepared, 100)) {
                throw new ServiceException(Constants.CODE_500, "用户导入失败");
            }
            for (User user : prepared) {
                Role role = resolveManagedRole(user.getRole(), tenantId);
                bindManagedRole(user.getId(), role);
                usernameBloomFilter.put(user.getUsername());
            }
            return prepared.size();
        });
    }

    private User buildManagedUser(UserUpdateDTO request, User existing, Long tenantId,
                                  Role role, boolean creating) {
        User user = new User();
        if (existing != null) {
            user.setId(existing.getId());
            user.setUsername(existing.getUsername());
            user.setNickname(existing.getNickname());
            user.setEmail(existing.getEmail());
            user.setPhone(existing.getPhone());
            user.setAddress(existing.getAddress());
            user.setAvatarUrl(existing.getAvatarUrl());
            user.setRole(existing.getRole());
            user.setBirthday(existing.getBirthday());
            user.setTotalPoints(existing.getTotalPoints());
            user.setGender(existing.getGender());
            user.setIsRegister(existing.getIsRegister());
            user.setVersion(existing.getVersion());
        }
        user.setTenantId(tenantId);

        if (StrUtil.isNotBlank(request.getUsername())) {
            user.setUsername(StrUtil.trim(request.getUsername()));
        }
        if (creating && StrUtil.isBlank(user.getUsername())) {
            throw new ValidationException(Constants.CODE_700, "用户账号不能为空");
        }
        if (creating) {
            user.setPassword(hashNewPassword(request.getPassword(), "初始密码"));
            user.setIsRegister(Boolean.TRUE);
        }
        if (request.getNickname() != null) {
            user.setNickname(StrUtil.trim(request.getNickname()));
        }
        if (request.getEmail() != null) {
            user.setEmail(trimToNull(request.getEmail()));
        }
        if (request.getPhone() != null) {
            user.setPhone(trimToNull(request.getPhone()));
        }
        if (request.getAddress() != null) {
            user.setAddress(trimToNull(request.getAddress()));
        }
        if (request.getAvatarUrl() != null) {
            user.setAvatarUrl(trimToNull(request.getAvatarUrl()));
        }
        if (request.getBirthday() != null) {
            user.setBirthday(trimToNull(request.getBirthday()));
        }
        if (request.getGender() != null) {
            user.setGender(trimToNull(request.getGender()));
        }
        if (request.getTotalPoints() != null) {
            user.setTotalPoints(request.getTotalPoints());
        }
        if (role != null) {
            user.setRole(role.getFlag());
        } else if (StrUtil.isBlank(user.getRole())) {
            user.setRole("ROLE_USER");
        }
        if (request.getVersion() != null) {
            user.setVersion(request.getVersion());
        }
        validateManagedUserFields(request);
        return user;
    }

    /**
     * 管理端新增/编辑用户的字段长度与格式约束。
     *
     * <p>之前超长输入会直接报数据库 DataIntegrityViolation，前端只能看到“数据操作失败”，
     * 这里提前给出明确的字段提示；只校验请求里真正传入的字段，避免历史数据阻断其他字段的更新。
     */
    private void validateManagedUserFields(UserUpdateDTO request) {
        String username = trimToNull(request.getUsername());
        if (username != null) {
            if (username.length() > 50) {
                throw new ValidationException(Constants.CODE_700, "用户账号长度不能超过 50 个字符");
            }
            if (!USERNAME_PATTERN.matcher(username).matches()) {
                throw new ValidationException(Constants.CODE_700, "用户账号只能包含字母、数字、下划线、点、横线和 @");
            }
        }
        String nickname = trimToNull(request.getNickname());
        if (nickname != null && nickname.length() > 50) {
            throw new ValidationException(Constants.CODE_700, "昵称长度不能超过 50 个字符");
        }
        String email = trimToNull(request.getEmail());
        if (email != null) {
            if (email.length() > 50 || !EMAIL_PATTERN.matcher(email).matches()) {
                throw new ValidationException(Constants.CODE_700, "邮箱格式不正确");
            }
        }
        String phone = trimToNull(request.getPhone());
        if (phone != null && !PHONE_PATTERN.matcher(phone).matches()) {
            throw new ValidationException(Constants.CODE_700, "手机号格式不正确");
        }
        String address = trimToNull(request.getAddress());
        if (address != null && address.length() > 255) {
            throw new ValidationException(Constants.CODE_700, "地址长度不能超过 255 个字符");
        }
        String avatarUrl = trimToNull(request.getAvatarUrl());
        if (avatarUrl != null && avatarUrl.length() > 255) {
            throw new ValidationException(Constants.CODE_700, "头像地址长度不能超过 255 个字符");
        }
    }

    private String hashNewPassword(String password, String fieldName) {
        requireRawPassword(password, fieldName);
        return PasswordHelper.hashPassword(password.trim());
    }

    private String normalizeImportedPassword(String password, int rowNumber) {
        if (StrUtil.isBlank(password)) {
            throw new ValidationException(Constants.CODE_704, "第" + rowNumber + "行密码不能为空");
        }
        String normalized = password.trim();
        if (PasswordHelper.isBCrypt(normalized) || normalized.matches("(?i)^[a-f0-9]{32}$")) {
            return normalized;
        }
        requireRawPassword(normalized, "第" + rowNumber + "行密码");
        return PasswordHelper.hashPassword(normalized);
    }

    private void assertUsernameAvailable(String username, Long excludedUserId) {
        User duplicate = getOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, username)
                .last("LIMIT 1"));
        if (duplicate != null && !Objects.equals(duplicate.getId(), excludedUserId)) {
            throw new ValidationException(Constants.CODE_601, "用户账号已存在：" + username);
        }
    }

    private void bindManagedRole(Long userId, Role role) {
        if (userId == null || role == null || role.getId() == null) {
            throw new ServiceException(Constants.CODE_500, "用户角色绑定失败");
        }
        userRoleMapper.deleteByUserId(userId);
        UserRole binding = new UserRole();
        binding.setUserId(userId);
        binding.setRoleId(Long.valueOf(role.getId()));
        if (userRoleMapper.insert(binding) <= 0) {
            throw new ServiceException(Constants.CODE_500, "用户角色绑定失败");
        }
    }

    /**
     * 维护用户与部门的关联。
     *
     * <p>用户列表按部门树筛选依赖 sys_user_dept，管理端新增/编辑用户必须同步写入，
     * 否则新建用户会变成“无部门”用户，在部门视角下彻底消失。</p>
     *
     * <p>deptId 为空表示“保持原样”（编辑不动部门）；部门的租户归属强制校验，
     * 避免把用户绑定到其他租户的部门。</p>
     */
    private void bindManagedDept(Long userId, Long deptId, Long tenantId) {
        if (userId == null) {
            return;
        }
        if (deptId == null || deptId <= 0) {
            userDeptMapper.deleteByUserId(userId, tenantId);
            return;
        }
        Dept dept = TenantUtils.withoutTenantIsolation(() -> deptMapper.selectById(deptId));
        if (dept == null) {
            throw new ValidationException(Constants.CODE_602, "部门不存在或已停用");
        }
        if (tenantProperties.isEnabled()
                && !Objects.equals(normalizeTenantId(dept.getTenantId()), tenantId)) {
            throw new ForbiddenException("不能把用户绑定到其他租户的部门");
        }
        userDeptMapper.deleteByUserId(userId, tenantId);
        UserDept binding = new UserDept();
        binding.setUserId(userId);
        binding.setDeptId(deptId);
        if (tenantId != null) {
            binding.setTenantId(tenantId);
        }
        if (userDeptMapper.insert(binding) <= 0) {
            throw new ServiceException(Constants.CODE_500, "用户部门绑定失败");
        }
    }

    private Role resolveManagedRole(String requestedRole, Long tenantId) {
        String roleFlag = StrUtil.isBlank(requestedRole) ? "ROLE_USER" : StrUtil.trim(requestedRole);
        Role role = withTenantContext(tenantId, () -> roleMapper.selectOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getFlag, roleFlag)
                .eq(Role::getStatus, 0)
                .last("LIMIT 1")));
        if (role == null || (role.getStatus() != null && role.getStatus() != 0)) {
            throw new ValidationException(Constants.CODE_703, "角色不存在或已停用：" + roleFlag);
        }
        if (tenantProperties.isEnabled()
                && !Objects.equals(normalizeTenantId(role.getTenantId()), tenantId)) {
            throw new ForbiddenException("不能为用户分配其他租户的角色");
        }
        return role;
    }

    private Long resolveCreateTenantId(LoginUser operator, Long requestedTenantId,
                                       boolean canAccessAllTenantData) {
        if (!tenantProperties.isEnabled()) {
            return null;
        }
        if (canAccessAllTenantData) {
            if (!isPositive(requestedTenantId)) {
                throw new ValidationException(Constants.CODE_700, "跨租户新增用户必须指定所属租户");
            }
            requireTenant(requestedTenantId, true);
            return requestedTenantId;
        }
        Long currentTenantId = requireOperatorTenantId(operator);
        if (requestedTenantId != null && !Objects.equals(currentTenantId, requestedTenantId)) {
            throw new ForbiddenException("不能把用户创建到其他租户");
        }
        requireTenant(currentTenantId, true);
        return currentTenantId;
    }

    private Long resolveUpdateTenantId(LoginUser operator, User existing,
                                       Long requestedTenantId, boolean canAccessAllTenantData) {
        if (!tenantProperties.isEnabled()) {
            return null;
        }
        Long existingTenantId = normalizeTenantId(existing.getTenantId());
        if (existingTenantId == null) {
            throw new ValidationException(Constants.CODE_600, "用户缺少租户信息");
        }
        if (!canAccessAllTenantData) {
            Long currentTenantId = requireOperatorTenantId(operator);
            if (!Objects.equals(currentTenantId, existingTenantId)) {
                throw new ForbiddenException("不能访问其他租户的用户");
            }
            if (requestedTenantId != null && !Objects.equals(currentTenantId, requestedTenantId)) {
                throw new ForbiddenException("不能把用户转移到其他租户");
            }
            return currentTenantId;
        }
        if (requestedTenantId == null) {
            return existingTenantId;
        }
        if (!isPositive(requestedTenantId)) {
            throw new ValidationException(Constants.CODE_700, "所属租户不正确");
        }
        requireTenant(requestedTenantId, false);
        return requestedTenantId;
    }

    private Tenant requireTenant(Long tenantId, boolean requireActive) {
        if (!isPositive(tenantId)) {
            throw new ValidationException(Constants.CODE_700, "所属租户不正确");
        }
        Tenant tenant = TenantUtils.withoutTenantIsolation(() -> tenantService.getById(tenantId));
        if (tenant == null) {
            throw new ValidationException(Constants.CODE_602, "所属租户不存在");
        }
        if (requireActive && tenant.getStatus() != null && tenant.getStatus() != 0) {
            throw new ValidationException(Constants.CODE_603, "所属租户已停用");
        }
        if (requireActive && tenant.getExpireTime() != null && tenant.getExpireTime().before(new Date())) {
            throw new ValidationException(Constants.CODE_603, "所属租户服务已到期");
        }
        return tenant;
    }

    /** 平台级特权角色标识：持有这些角色的账号只能由平台管理员维护。 */
    private static final Set<String> PLATFORM_PRIVILEGED_ROLE_FLAGS =
            Set.of("ROLE_ADMIN", "ROLE_SUPER_ADMIN", "ROLE_PLATFORM_ADMIN");

    /**
     * 校验操作者能否管理目标账号。
     *
     * <p>只做租户校验是不够的：单租户模式下企业管理员和平台管理员的根部门可能相同，
     * 「本部门及以下」会把超管算进可见范围，于是企业管理员能改超管资料、重置超管密码，
     * 等于账号接管。因此非平台管理员（dataScope 不等于 1）不得操作持有平台级角色的账号。</p>
     */
    private void assertManageableUser(User target, LoginUser operator) {
        if (target == null || operator == null || target.getId() == null) {
            return;
        }
        if (DataScopeAccess.canAccessAllTenantData(operator)) {
            return;
        }
        if (operator.getId() != null
                && String.valueOf(operator.getId()).equals(String.valueOf(target.getId()))) {
            return;
        }
        List<String> flags = userRoleMapper.selectRoleFlagsByUserId(
                target.getId(), tenantProperties.isEnabled() ? normalizeTenantId(target.getTenantId()) : null);
        boolean privileged = flags != null && flags.stream()
                .filter(java.util.Objects::nonNull)
                .map(flag -> flag.trim().toUpperCase(java.util.Locale.ROOT))
                .anyMatch(PLATFORM_PRIVILEGED_ROLE_FLAGS::contains);
        if (privileged) {
            throw new ForbiddenException("无权操作平台管理员账号");
        }
    }

    private User findAccessibleUser(Long userId, LoginUser operator) {
        if (userId == null) {
            return null;
        }
        if (tenantProperties.isEnabled() && DataScopeAccess.canAccessAllTenantData(operator)) {
            return TenantUtils.withoutTenantIsolation(() -> getById(userId));
        }
        Long tenantId = tenantProperties.isEnabled() ? requireOperatorTenantId(operator) : null;
        return withTenantContext(tenantId, () -> getById(userId));
    }

    @Override
    public User getAccessibleUser(Long userId) {
        User user = findAccessibleUser(userId, requireCurrentUser());
        // 对外接口必须脱敏，密码哈希只在服务内部使用。
        return user == null ? null : user.withoutSecrets();
    }

    /** 本人资料更新的字段长度与格式约束，避免脏数据直接落库。 */
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");
    /** 账号允许字母、数字、下划线、点、横线与 @，与 sys_user.username varchar(50) 对齐。 */
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_@.\\-]{1,50}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9+\\-() ]{5,20}$");

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateSelfProfile(UserProfileUpdateDTO request) {
        if (request == null) {
            throw new ValidationException(Constants.CODE_700, "资料参数不能为空");
        }
        LoginUser operator = requireCurrentUser();
        User existing = getById(operator.getId());
        if (existing == null) {
            throw new ValidationException(Constants.CODE_602, "用户不存在或无权访问");
        }

        String nickname = trimToNull(request.getNickname());
        if (nickname != null && nickname.length() > 50) {
            throw new ValidationException(Constants.CODE_700, "昵称长度不能超过 50 个字符");
        }
        String email = trimToNull(request.getEmail());
        if (email != null && (email.length() > 100 || !EMAIL_PATTERN.matcher(email).matches())) {
            throw new ValidationException(Constants.CODE_700, "邮箱格式不正确");
        }
        String phone = trimToNull(request.getPhone());
        if (phone != null && !PHONE_PATTERN.matcher(phone).matches()) {
            throw new ValidationException(Constants.CODE_700, "手机号格式不正确");
        }
        String gender = trimToNull(request.getGender());
        if (gender != null && gender.length() > 10) {
            throw new ValidationException(Constants.CODE_700, "性别取值不合法");
        }
        String birthday = trimToNull(request.getBirthday());
        if (birthday != null && birthday.length() > 20) {
            throw new ValidationException(Constants.CODE_700, "生日格式不正确");
        }
        String address = trimToNull(request.getAddress());
        if (address != null && address.length() > 200) {
            throw new ValidationException(Constants.CODE_700, "地址长度不能超过 200 个字符");
        }
        String avatarUrl = trimToNull(request.getAvatarUrl());
        if (avatarUrl != null && avatarUrl.length() > 500) {
            throw new ValidationException(Constants.CODE_700, "头像地址过长");
        }

        LambdaUpdateWrapper<User> wrapper = new LambdaUpdateWrapper<User>().eq(User::getId, existing.getId());
        boolean changed = false;
        if (request.getNickname() != null) {
            wrapper.set(User::getNickname, nickname);
            changed = true;
        }
        if (request.getEmail() != null) {
            wrapper.set(User::getEmail, email);
            changed = true;
        }
        if (request.getPhone() != null) {
            wrapper.set(User::getPhone, phone);
            changed = true;
        }
        if (request.getGender() != null) {
            wrapper.set(User::getGender, gender);
            changed = true;
        }
        if (request.getBirthday() != null) {
            wrapper.set(User::getBirthday, birthday);
            changed = true;
        }
        if (request.getAddress() != null) {
            wrapper.set(User::getAddress, address);
            changed = true;
        }
        if (request.getAvatarUrl() != null) {
            wrapper.set(User::getAvatarUrl, avatarUrl);
            changed = true;
        }
        if (!changed) {
            throw new ValidationException(Constants.CODE_700, "没有需要更新的资料项");
        }
        // update 返回 false 还可能表示“值未变化”，此处已确认用户存在，可忽略影响行数。
        update(wrapper);
        refreshCachedProfile(existing.getId(), request);
        return true;
    }

    /**
     * 同步登录态缓存里的资料字段。
     *
     * <p>不能直接删除 {@code RedisKeys.user(id)}：JWT 过滤器要求该会话缓存存在，
     * 删掉会让用户刚保存完资料，下一次请求就返回 401「登录会话已过期」。
     * 这里改为就地更新缓存内容，并保留会话剩余有效期。</p>
     */
    private void refreshCachedProfile(Long userId, UserProfileUpdateDTO request) {
        LoginUser cached = getLoginUserFromRedis(userId);
        if (cached == null) {
            return;
        }
        if (request.getNickname() != null) {
            cached.setNickname(trimToNull(request.getNickname()));
        }
        if (request.getEmail() != null) {
            cached.setEmail(trimToNull(request.getEmail()));
        }
        if (request.getPhone() != null) {
            cached.setPhone(trimToNull(request.getPhone()));
        }
        if (request.getGender() != null) {
            cached.setGender(trimToNull(request.getGender()));
        }
        if (request.getBirthday() != null) {
            cached.setBirthday(trimToNull(request.getBirthday()));
        }
        if (request.getAddress() != null) {
            cached.setAddress(trimToNull(request.getAddress()));
        }
        if (request.getAvatarUrl() != null) {
            cached.setAvatarUrl(trimToNull(request.getAvatarUrl()));
        }
        Long ttl = redisUtils.getExpire(RedisKeys.user(userId), TimeUnit.MILLISECONDS);
        if (ttl == null || ttl <= 0) {
            // 会话已无独立过期时间或即将过期，交给下一次登录重建，避免写入永久键。
            return;
        }
        redisUtils.setEx(RedisKeys.user(userId), LoginUserSessionCodec.encode(cached), ttl, TimeUnit.MILLISECONDS);
    }

    private LoginUser requireCurrentUser() {
        LoginUser operator = SecurityUtils.getCheckUser();
        if (operator == null || operator.getId() == null) {
            throw new UnauthorizedException(Constants.CODE_1005, "用户未登录");
        }
        return operator;
    }

    private Long requireOperatorTenantId(LoginUser operator) {
        Long tenantId = normalizeTenantId(operator == null ? null : operator.getTenantId());
        if (tenantId == null) {
            throw new ValidationException(Constants.CODE_600, "当前登录态缺少租户信息");
        }
        return tenantId;
    }

    private Long normalizeTenantId(Long tenantId) {
        return isPositive(tenantId) ? tenantId : null;
    }

    private boolean isPositive(Long value) {
        return value != null && value > 0;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim();
        return normalized.isEmpty() ? null : normalized;
    }

    private <T> T withTenantContext(Long tenantId, Supplier<T> action) {
        return TenantUtils.withTenantId(tenantProperties.isEnabled() ? tenantId : null, action);
    }

    /**
     * 部门筛选按部门树展开，确保选择公司时能够查到下属部门用户。
     * 最终用户表查询仍会经过数据权限拦截器，手工传入不可见部门不会扩大可见范围。
     */
    private void applyDepartmentFilter(LambdaQueryWrapperX<User> wrapper, Long deptId) {
        if (deptId == null || deptId <= 0) {
            return;
        }

        List<Long> descendantDeptIds = deptMapper.selectDescendantDeptIds(deptId);
        if (descendantDeptIds == null || descendantDeptIds.isEmpty()) {
            wrapper.eq(User::getId, -1L);
            return;
        }

        List<Long> userIds = userDeptMapper.selectUserIdsByDeptIds(descendantDeptIds);
        if (userIds == null || userIds.isEmpty()) {
            wrapper.eq(User::getId, -1L);
            return;
        }
        wrapper.in(User::getId, userIds);
    }

    @Override
    public LoginUser getLoginUserFromRedis(Long userId) {
        String json = redisUtils.get(RedisKeys.user(userId));
        if (StrUtil.isNotBlank(json)) {
            return LoginUserSessionCodec.decode(json);
        }
        return null;
    }

    @Override
    public UserMenuVO getUserMenus() {
        LoginUser user = SecurityUtils.getCheckUser();
        if (user == null) {
            throw new UnauthorizedException(Constants.CODE_1005, "用户未登录");
        }

        LoginUser cached = getLoginUserFromRedis(user.getId());
        if (cached == null) {
            throw new UnauthorizedException(Constants.CODE_1005, "用户信息已过期，请重新登录");
        }

        boolean hasUserOverrides = hasUserMenuOverrides(user.getId());
        boolean hasTimeLimitedMenus = hasTimeLimitedRoleMenus(user.getId());
        boolean needsRefresh = isMenuVersionChanged(cached) || hasUserOverrides || hasTimeLimitedMenus;

        if (needsRefresh) {
            reloadUserMenus(cached);
            long ttl = computeMenuCacheTtl(user.getId());
            redisUtils.setEx(RedisKeys.user(cached.getId()),
                    LoginUserSessionCodec.encode(cached),
                    ttl,
                    TimeUnit.MILLISECONDS);
        }

        Set<Integer> effectiveMenuIds = menuAccessService == null
                ? null
                : menuAccessService.getEffectiveMenuIds(cached);
        UserMenuVO vo = new UserMenuVO();
        vo.setMenus(filterAccessibleMenus(cached.getMenus(), effectiveMenuIds));
        return vo;
    }

    /**
     * 检查用户的菜单版本快照是否与当前 Redis 中的版本一致
     */
    private boolean isMenuVersionChanged(LoginUser user) {
        Long currentMenuCacheVersion = menuCacheInvalidator.currentVersion();
        if (currentMenuCacheVersion == null
                || user.getMenuCacheVersion() == null
                || !currentMenuCacheVersion.equals(user.getMenuCacheVersion())) {
            return true;
        }
        if (user.getMenuVersions() == null || user.getMenuVersions().isEmpty()) {
            return true;
        }
        for (Map.Entry<String, Long> entry : user.getMenuVersions().entrySet()) {
            String currentVersionStr = redisUtils.get(RedisKeys.roleMenuVersion(entry.getKey()));
            long currentVersion = currentVersionStr != null ? Long.parseLong(currentVersionStr) : 0L;
            if (currentVersion != entry.getValue()) {
                return true;
            }
        }
        return false;
    }

    /**
     * 从 DB 重新加载用户菜单并更新版本快照
     */
    private void reloadUserMenus(LoginUser user) {
        // 固定本次重载的版本；重载期间若发生新的变更，下次请求会再次检测到版本不一致。
        long menuCacheVersion = menuCacheInvalidator.ensureVersion();
        Set<Integer> effectiveMenuIds = menuAccessService == null
                ? null
                : menuAccessService.getEffectiveMenuIds(user);
        List<Role> roles = loadMenuRoles(user);
        List<Menu> allMenus = new ArrayList<>();
        Set<Integer> addedIds = new HashSet<>();
        Map<String, Long> newVersions = new HashMap<>();

        // 1. 加载角色菜单
        for (Role role : roles) {
            List<Menu> roleMenus = getCachedRoleMenus(role);
            for (Menu menu : roleMenus) {
                if (!addedIds.contains(menu.getId())) {
                    allMenus.add(menu);
                    addedIds.add(menu.getId());
                }
            }
            String roleCacheKey = roleCacheKey(role);
            String versionStr = redisUtils.get(RedisKeys.roleMenuVersion(roleCacheKey));
            newVersions.put(roleCacheKey, versionStr != null ? Long.parseLong(versionStr) : 0L);
        }

        // 2. 应用角色限时授权（sys_role_menu_time）
        for (Role role : roles) {
            if (role.getId() == null) {
                continue;
            }
            Long roleId = role.getId().longValue();
            List<RoleMenuTime> roleMenuTimes = roleMenuTimeMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<RoleMenuTime>()
                            .eq(RoleMenuTime::getRoleId, roleId));
            java.util.Date now = new java.util.Date();
            for (RoleMenuTime rmt : roleMenuTimes) {
                if (addedIds.contains(rmt.getMenuId().intValue())) {
                    continue;
                }
                boolean inTimeWindow = (rmt.getStartTime() == null || !now.before(rmt.getStartTime()))
                        && (rmt.getEndTime() == null || !now.after(rmt.getEndTime()));
                if (!inTimeWindow) {
                    continue;
                }
                Menu menu = menuService.getById(rmt.getMenuId());
                if (menu != null && isMenuAllowed(menu, effectiveMenuIds)) {
                    allMenus.add(menu);
                    addedIds.add(menu.getId());
                }
            }
        }

        // 3. 应用用户额外授权（sys_user_menu）
        List<UserMenu> userMenus = userMenuService.findValidByUserId(user.getId());
        Set<Integer> removeIds = new HashSet<>();
        for (UserMenu um : userMenus) {
            if ("REMOVE".equals(um.getAuthorizationType())) {
                removeIds.add(um.getMenuId().intValue());
            }
        }
        // 移除被排除的角色菜单
        allMenus.removeIf(menu -> removeIds.contains(menu.getId()));
        // 添加额外授权的菜单
        java.util.Date now2 = new java.util.Date();
        for (UserMenu um : userMenus) {
            if (!"ADD".equals(um.getAuthorizationType())) {
                continue;
            }
            if (addedIds.contains(um.getMenuId().intValue())) {
                continue;
            }
            boolean inTimeWindow = (um.getStartTime() == null || !now2.before(um.getStartTime()))
                    && (um.getEndTime() == null || !now2.after(um.getEndTime()));
            if (!inTimeWindow) {
                continue;
            }
            Menu menu = menuService.getById(um.getMenuId());
            if (menu != null && isMenuAllowed(menu, effectiveMenuIds)) {
                allMenus.add(menu);
                addedIds.add(menu.getId());
            }
        }

        user.setMenus(filterAccessibleMenus(allMenus, effectiveMenuIds));
        user.setMenuVersions(newVersions);
        user.setMenuCacheVersion(menuCacheVersion);
    }

    /**
     * 按用户角色关联表中的角色 ID 加载菜单角色，避免用全局 roleFlag 把其他租户的同名角色带入当前用户。
     */
    private List<Role> loadMenuRoles(LoginUser user) {
        List<Long> roleIds = userRoleMapper.selectRoleIdsByUserId(user.getId());
        List<Role> roles = roleIds == null || roleIds.isEmpty()
                ? new ArrayList<>() : roleMapper.selectAssignedRoles(roleIds);
        if (roles == null) {
            roles = new ArrayList<>();
        }
        roles = roles.stream()
                .filter(role -> role != null && (role.getStatus() == null || role.getStatus() == 0))
                .filter(role -> belongsToUserTenant(role, user))
                .collect(Collectors.toList());
        if (!roles.isEmpty() || roleIds != null && !roleIds.isEmpty()) {
            return roles;
        }

        // 仅为历史上没有 sys_user_role 关联的数据保留单角色回退，并且仍然带租户条件。
        List<String> roleFlags = userRoleMapper.selectRoleFlagsByUserId(user.getId());
        if (roleFlags == null || roleFlags.isEmpty()) {
            return roles;
        }
        for (String roleFlag : roleFlags) {
            Role role = findRoleByFlag(roleFlag, user);
            if (role != null && (role.getStatus() == null || role.getStatus() == 0)
                    && belongsToUserTenant(role, user)) {
                roles.add(role);
            }
        }
        return roles.stream().collect(Collectors.collectingAndThen(
                Collectors.toMap(Role::getId, role -> role, (left, right) -> left, LinkedHashMap::new),
                map -> new ArrayList<>(map.values())));
    }

    private boolean belongsToUserTenant(Role role, LoginUser user) {
        if (!tenantProperties.isEnabled()) {
            return true;
        }
        return role.getTenantId() != null && Objects.equals(role.getTenantId(), user.getTenantId());
    }

    private boolean hasUserMenuOverrides(Long userId) {
        List<UserMenu> list = userMenuService.findByUserId(userId);
        return list != null && !list.isEmpty();
    }

    private boolean hasTimeLimitedRoleMenus(Long userId) {
        List<Long> roleIds = userRoleMapper.selectRoleIdsByUserId(userId);
        for (Long roleId : roleIds) {
            long count = roleMenuTimeMapper.selectCount(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<RoleMenuTime>()
                            .eq(RoleMenuTime::getRoleId, roleId));
            if (count > 0) {
                return true;
            }
        }
        return false;
    }

    private long computeMenuCacheTtl(Long userId) {
        long defaultTtl = TokenTimeUtil.getRefreshTokenMillisecondsTime();
        List<Long> roleIds = userRoleMapper.selectRoleIdsByUserId(userId);
        java.util.Date now = new java.util.Date();
        long earliestExpiry = Long.MAX_VALUE;

        for (Long roleId : roleIds) {
            List<RoleMenuTime> roleMenuTimes = roleMenuTimeMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<RoleMenuTime>()
                            .eq(RoleMenuTime::getRoleId, roleId));
            for (RoleMenuTime rmt : roleMenuTimes) {
                if (rmt.getEndTime() != null && rmt.getEndTime().after(now)) {
                    earliestExpiry = Math.min(earliestExpiry, rmt.getEndTime().getTime() - now.getTime());
                }
            }
        }

        List<UserMenu> userMenus = userMenuService.findByUserId(userId);
        for (UserMenu um : userMenus) {
            if (um.getEndTime() != null && um.getEndTime().after(now)) {
                earliestExpiry = Math.min(earliestExpiry, um.getEndTime().getTime() - now.getTime());
            }
        }

        if (earliestExpiry == Long.MAX_VALUE) {
            return defaultTtl;
        }
        return Math.min(defaultTtl, Math.max(earliestExpiry, 60_000L));
    }

    @Override
    public UserDTO getAccessibleUserDetail(Long userId) {
        return toUserDTO(getAccessibleUser(userId));
    }

    /**
     * 软删除用户时同步清理角色/部门关联。
     *
     * <p>sys_user 走逻辑删除，但 sys_user_dept 与 sys_user_role 是真实关联行，
     * 不清理会在部门成员统计、按部门筛选里留下幽灵记录。</p>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeById(java.io.Serializable id) {
        boolean removed = super.removeById(id);
        if (removed && id != null) {
            Long userId = Long.valueOf(String.valueOf(id));
            userDeptMapper.deleteByUserId(userId);
            userRoleMapper.deleteByUserId(userId);
            redisUtils.delete(RedisKeys.user(userId));
        }
        return removed;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeByIds(java.util.Collection<?> list) {
        boolean removed = super.removeByIds(list);
        if (removed && list != null) {
            for (Object id : list) {
                if (id == null) {
                    continue;
                }
                Long userId = Long.valueOf(String.valueOf(id));
                userDeptMapper.deleteByUserId(userId);
                userRoleMapper.deleteByUserId(userId);
                redisUtils.delete(RedisKeys.user(userId));
            }
        }
        return removed;
    }

    private UserDTO toUserDTO(User user) {
        if (user == null) {
            return null;
        }
        // 显式复制，避免 Hutool 在带有泛型父类的实体上漏拷贝子类字段。
        UserDTO dto = new UserDTO();
        dto.setId(user.getId());
        dto.setTenantId(user.getTenantId());
        dto.setUsername(user.getUsername());
        dto.setNickname(user.getNickname());
        dto.setEmail(user.getEmail());
        dto.setPhone(user.getPhone());
        dto.setAddress(user.getAddress());
        dto.setAvatarUrl(user.getAvatarUrl());
        dto.setRole(user.getRole());
        dto.setRoleFlags(user.getRoleFlags());
        dto.setRoleIds(user.getRoleIds());
        dto.setBirthday(user.getBirthday());
        dto.setTotalPoints(user.getTotalPoints());
        dto.setGender(user.getGender());
        dto.setIsRegister(user.getIsRegister());
        dto.setVersion(user.getVersion());
        dto.setCreateBy(user.getCreateBy());
        dto.setCreateTime(user.getCreateTime());
        dto.setUpdateBy(user.getUpdateBy());
        dto.setUpdateTime(user.getUpdateTime());
        dto.setIsDeleted(user.getIsDeleted());
        dto.setDeptIds(userDeptMapper.selectDeptIdsByUserId(user.getId()));
        return dto;
    }

    /**
     * 带双重检查锁的角色菜单缓存读取
     */
    private List<Menu> getCachedRoleMenus(Role role) {
        String roleKey = roleCacheKey(role);
        String cacheKey = RedisKeys.roleMenus(roleKey);
        String cached = redisUtils.get(cacheKey);
        if (StrUtil.isNotBlank(cached)) {
            return JSON.parseArray(cached, Menu.class);
        }
        synchronized (this) {
            cached = redisUtils.get(cacheKey);
            if (StrUtil.isNotBlank(cached)) {
                return JSON.parseArray(cached, Menu.class);
            }
            List<Menu> menus = getRoleMenus(role);
            redisUtils.setEx(cacheKey, JSONObject.toJSONString(menus), 30, TimeUnit.MINUTES);
            return menus;
        }
    }

    @Override
    public User createSocialUser(User user) {
        if (user == null || StrUtil.isBlank(user.getUsername())) {
            throw new ValidationException(Constants.CODE_700, "用户账号不能为空");
        }
        Long tenantId = tenantProperties.isEnabled() ? normalizeTenantId(user.getTenantId()) : null;
        if (tenantProperties.isEnabled() && tenantId == null) {
            throw new ValidationException(Constants.CODE_600, "用户缺少租户信息");
        }
        return withTenantContext(tenantId, () -> {
            // 并发注册同名账号时先占位，防止重复入库
            bizUniqueGuard.reserve("user:create",
                    (tenantId == null ? 0L : tenantId) + ":" + StrUtil.trim(user.getUsername()).toLowerCase(Locale.ROOT),
                    15, "该账号正在创建中，请勿重复提交，请稍后重试");
            User existing = getOne(new LambdaQueryWrapper<User>()
                    .eq(User::getUsername, user.getUsername())
                    .last("LIMIT 1"));
            if (existing != null) {
                throw new ValidationException(Constants.CODE_601, "用户名已存在");
            }
            if (StrUtil.isNotBlank(user.getPassword()) && !PasswordHelper.isBCrypt(user.getPassword())) {
                user.setPassword(PasswordHelper.hashPassword(user.getPassword().trim()));
            }
            if (!save(user)) {
                throw new ServiceException(Constants.CODE_500, "用户创建失败");
            }
            usernameBloomFilter.put(user.getUsername());
            return user;
        });
    }

    @Override
    public User validateLocalAccount(String username, String password, Long tenantId) {
        LoginUser loginUser = new LoginUser();
        loginUser.setUsername(username);
        loginUser.setPassword(password);
        loginUser.setTenantId(tenantId);
        return getUserInfo(loginUser);
    }

    /**
     * 布隆过滤器探测（失败时按“可能存在”处理，保证可用性优先）
     */
    private boolean bloomMaybeContains(String username) {
        try {
            return usernameBloomFilter.mightContain(username);
        } catch (Exception e) {
            log.warn("布隆过滤器不可用，降级为直查数据库: {}", e.getMessage());
            return true;
        }
    }

    /** 连续登录失败阈值（默认 10 次），可通过 sys_config 或环境变量调整 */
    @org.springframework.beans.factory.annotation.Value("${miosen.security.login.max-fail:10}")
    private int loginMaxFail = 10;

    /** 失败计数窗口（分钟） */
    @org.springframework.beans.factory.annotation.Value("${miosen.security.login.fail-window-minutes:10}")
    private long loginFailWindowMinutes = 10L;

    /** 锁定时长（分钟） */
    @org.springframework.beans.factory.annotation.Value("${miosen.security.login.lock-minutes:5}")
    private long loginLockMinutes = 5L;

    /** 登录锁定校验：超出失败次数阈值后在锁定窗口内直接拒绝，防暴力破解。 */
    private void assertLoginNotLocked(String username) {
        String name = StrUtil.trim(username);
        if (StrUtil.isBlank(name)) {
            return;
        }
        try {
            if (Boolean.TRUE.equals(redisUtils.hasKey(RedisKeys.loginLock(name)))) {
                throw new RateLimitException(Constants.CODE_429,
                        "登录失败次数过多，账号已临时锁定，请 " + loginLockMinutes + " 分钟后重试");
            }
        } catch (RateLimitException e) {
            throw e;
        } catch (Exception e) {
            log.warn("登录锁定状态检查失败，降级放行: {}", e.getMessage());
        }
    }

    /** 记录一次凭据失败，达到阈值后写入锁定标记。 */
    private void recordLoginFailure(String username) {
        String name = StrUtil.trim(username);
        if (StrUtil.isBlank(name)) {
            return;
        }
        try {
            String failKey = RedisKeys.loginFail(name);
            Long count = redisUtils.incrBy(failKey, 1);
            if (count != null && count == 1L) {
                redisUtils.expire(failKey, loginFailWindowMinutes, TimeUnit.MINUTES);
            }
            if (count != null && count >= loginMaxFail) {
                redisUtils.setEx(RedisKeys.loginLock(name), "1", loginLockMinutes, TimeUnit.MINUTES);
                redisUtils.delete(failKey);
                log.warn("用户 {} 连续登录失败 {} 次，已临时锁定 {} 分钟", name, count, loginLockMinutes);
            }
        } catch (Exception e) {
            log.warn("登录失败计数写入异常: {}", e.getMessage());
        }
    }

    /** 登录成功后清空失败计数。 */
    private void clearLoginFailure(String username) {
        String name = StrUtil.trim(username);
        if (StrUtil.isBlank(name)) {
            return;
        }
        try {
            redisUtils.delete(RedisKeys.loginFail(name));
        } catch (Exception e) {
            log.warn("清理登录失败计数失败: {}", e.getMessage());
        }
    }

    private User getUserInfo(LoginUser loginUser) {
        // 布隆过滤器仅做负向加速：误判漏判（新注册用户、第三方注册、外部导入）时仍必须回查数据库，
        // 否则一旦 Redis 中的位图未包含该用户名，真实存在的账号将无法登录。
        boolean maybeExists = bloomMaybeContains(loginUser.getUsername());
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<User>()
                .eq(User::getUsername, loginUser.getUsername());
        Long tenantId = resolveLoginTenantId(loginUser);
        if (tenantProperties.isEnabled() && (tenantId == null || tenantId <= 0)) {
            throw new ValidationException(Constants.CODE_600, "启用租户隔离后必须指定租户");
        }
        return TenantUtils.withTenantId(tenantId, () -> {
            User one = getOne(queryWrapper);
            if (one == null) {
                recordLoginFailure(loginUser.getUsername());
                throw new ValidationException(Constants.CODE_600, "用户名或密码错误");
            }
            if (!maybeExists) {
                // 数据库命中但布隆过滤器漏判：回填，避免每次登录都退化到全表查询
                try {
                    usernameBloomFilter.put(one.getUsername());
                } catch (Exception e) {
                    log.warn("回填用户名布隆过滤器失败: {}", e.getMessage());
                }
            }
            // 使用BCrypt验证密码（兼容旧MD5密码）
            if (!PasswordHelper.checkPassword(loginUser.getPassword(), one.getPassword())) {
                recordLoginFailure(loginUser.getUsername());
                throw new ValidationException(Constants.CODE_600, "用户名或密码错误");
            }
            // 自动迁移旧MD5密码到BCrypt
            if (!PasswordHelper.isBCrypt(one.getPassword())) {
                one.setPassword(PasswordHelper.hashPassword(loginUser.getPassword()));
                updateById(one);
            }
            return one;
        });
    }


    private Long resolveLoginTenantId(LoginUser loginUser) {
        if (!tenantProperties.isEnabled()) {
            return null;
        }
        Tenant tenant = StrUtil.isNotBlank(loginUser.getTenantCode())
                ? tenantService.getActiveTenantForLogin(loginUser.getTenantCode())
                : tenantService.getActiveTenantForLogin(loginUser.getTenantId());
        loginUser.setTenantId(tenant.getId());
        loginUser.setTenantName(tenant.getName());
        return tenant.getId();
    }

    /**
     * 获取当前角色的菜单列表（递归筛选，支持任意层级）
     * 不修改原始缓存对象，创建副本避免污染共享缓存
     */
    private List<Menu> getRoleMenus(Role role) {
        if (role == null || role.getId() == null) {
            return new ArrayList<>();
        }
        Set<Integer> menuIds = new HashSet<>(roleMenuMapper.selectByRoleId(role.getId()));
        Set<Integer> tenantMenuIds = null;
        if (tenantProperties.isEnabled() && role.getTenantId() != null && role.getTenantId() > 0
                && menuAccessService != null) {
            // Resolve the tenant menu boundary once per role, not once per menu node.
            tenantMenuIds = menuAccessService.getEffectiveMenuIdsForTenant(role.getTenantId());
        }
        List<Menu> menus = menuService.findMenus("");
        return filterTree(menus, menuIds, tenantMenuIds);
    }

    /**
     * 递归筛选菜单树（仅保留角色拥有的菜单，支持任意层级）
     */
    private List<Menu> filterTree(List<Menu> source, Set<Integer> menuIds, Set<Integer> tenantMenuIds) {
        List<Menu> result = new ArrayList<>();
        if (source == null) return result;
        Set<Integer> safeMenuIds = menuIds == null ? Set.of() : menuIds;
        for (Menu menu : source) {
            if (!safeMenuIds.contains(menu.getId())
                    || (tenantMenuIds != null && !tenantMenuIds.contains(menu.getId()))) {
                continue;
            }
            Menu copy = copyMenu(menu);
            copy.setChildren(filterTree(menu.getChildren(), safeMenuIds, tenantMenuIds));
            result.add(copy);
        }
        return result;
    }

    private Role findRoleByFlag(String roleFlag, LoginUser user) {
        if (StrUtil.isBlank(roleFlag)) {
            return null;
        }
        if (tenantProperties.isEnabled()) {
            if (user == null || user.getTenantId() == null || user.getTenantId() <= 0) {
                return null;
            }
            return roleMapper.selectByTenantIdAndFlag(user.getTenantId(), roleFlag);
        }
        return roleMapper.selectOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getFlag, roleFlag)
                .eq(Role::getIsDeleted, 0)
                .last("LIMIT 1"));
    }

    private String roleCacheKey(Role role) {
        if (role == null || role.getId() == null) {
            return "unknown";
        }
        long tenantId = role.getTenantId() == null ? 0L : role.getTenantId();
        return tenantId + ":" + role.getId();
    }

    /** 对 Redis 中的旧菜单缓存再次执行范围过滤，避免旧登录态越过菜单边界。 */
    private List<Menu> filterAccessibleMenus(List<Menu> source, Set<Integer> effectiveMenuIds) {
        List<Menu> result = new ArrayList<>();
        if (source == null) {
            return result;
        }
        for (Menu menu : source) {
            if (menu == null || !isMenuAllowed(menu, effectiveMenuIds)) {
                continue;
            }
            if (!tenantProperties.isEnabled() && ("/tenant-management".equals(menu.getPath())
                    || "system/tenant/index".equals(menu.getPagePath()))) {
                continue;
            }
            Menu copy = copyMenu(menu);
            copy.setChildren(filterAccessibleMenus(menu.getChildren(), effectiveMenuIds));
            result.add(copy);
        }
        return result;
    }

    private boolean isMenuAllowed(Menu menu, Set<Integer> effectiveMenuIds) {
        return menu != null && (effectiveMenuIds == null || effectiveMenuIds.contains(menu.getId()));
    }

    /**
     * 创建Menu浅拷贝（仅复制数据库字段，不复制children引用）
     */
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

}
