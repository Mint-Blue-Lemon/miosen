package com.eighteenChen.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.eighteenChen.AuthEntity.dto.PasswordRegisterDTO;
import com.eighteenChen.Config.RegistrationProperties;
import com.eighteenChen.UserEntity.Dept;
import com.eighteenChen.UserEntity.Role;
import com.eighteenChen.UserEntity.Tenant;
import com.eighteenChen.UserEntity.User;
import com.eighteenChen.UserEntity.UserDept;
import com.eighteenChen.UserEntity.UserRole;
import com.eighteenChen.UserEntity.dto.TenantSaveDTO;
import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.common.exception.RateLimitException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.util.crypto.PasswordHelper;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.mapper.DeptMapper;
import com.eighteenChen.mapper.RoleMapper;
import com.eighteenChen.mapper.UserDeptMapper;
import com.eighteenChen.mapper.UserRoleMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;

/** 公开密码注册；所有角色和归属由服务端决定，失败时企业、账号和关系一起回滚。 */
@Service
public class PasswordRegistrationService {
    private final RegistrationProperties policy;
    private final TenantProperties tenants;
    private final IUserService users;
    private final ITenantService tenantService;
    private final RoleMapper roles;
    private final DeptMapper departments;
    private final UserRoleMapper userRoles;
    private final UserDeptMapper userDepartments;
    private final RedisUtils redis;

    public PasswordRegistrationService(RegistrationProperties policy, TenantProperties tenants,
            IUserService users, ITenantService tenantService, RoleMapper roles, DeptMapper departments,
            UserRoleMapper userRoles, UserDeptMapper userDepartments, RedisUtils redis) {
        this.policy = policy;
        this.tenants = tenants;
        this.users = users;
        this.tenantService = tenantService;
        this.roles = roles;
        this.departments = departments;
        this.userRoles = userRoles;
        this.userDepartments = userDepartments;
        this.redis = redis;
    }

    public boolean isAvailable() {
        return policy.isEnabled() && policy.isPasswordEnabled() && !policy.isRequireContactVerification()
                && (!tenants.isEnabled() || policy.isTenantSelfServiceEnabled());
    }

    @Transactional(rollbackFor = Exception.class)
    public RegistrationResult register(PasswordRegisterDTO request, String ip) {
        if (!isAvailable()) {
            throw new ForbiddenException(Constants.CODE_403, "当前系统未开放普通账号注册，请使用已验证的第三方账号或联系管理员");
        }
        if (!request.isTermsAccepted()) {
            throw new ValidationException("请先同意服务条款和隐私政策");
        }
        if (request.getPassword() == null || request.getPassword().trim().length() < 8) {
            throw new ValidationException("密码去除首尾空格后不能少于8位");
        }
        String limitKey = RedisKeys.bizLock("public-registration", StrUtil.blankToDefault(ip, "unknown"));
        Long attempts = redis.incrBy(limitKey, 1);
        if (Long.valueOf(1).equals(attempts)) redis.expire(limitKey, 10, TimeUnit.MINUTES);
        if (attempts == null || attempts > 10) {
            throw new RateLimitException(Constants.CODE_429, "注册过于频繁，请稍后重试");
        }
        if (!tenants.isEnabled()) {
            if (StrUtil.isNotBlank(request.getTenantCode())
                    || StrUtil.isNotBlank(request.getTenantName())) {
                throw new ValidationException("当前为非租户模式，无需填写企业开通信息");
            }
            return TenantUtils.withTenantId(tenants.getDefaultTenantId(),
                    () -> createAccount(request, tenants.getDefaultTenantId(), null));
        }
        if (StrUtil.isBlank(request.getTenantName()) || StrUtil.isBlank(request.getTenantCode())) {
            throw new ValidationException("请填写企业名称和企业编码");
        }
        TenantSaveDTO input = new TenantSaveDTO();
        input.setName(request.getTenantName());
        input.setTenantCode(request.getTenantCode());
        input.setContactName(request.getNickname());
        input.setContactPhone(request.getPhone());
        Tenant tenant = TenantUtils.withoutTenantIsolation(() -> tenantService.addSelfServiceTenant(
                input, policy.isRequireTenantApproval()));
        return TenantUtils.withTenantId(tenant.getId(), () -> createAccount(request, tenant.getId(), tenant));
    }

    private RegistrationResult createAccount(PasswordRegisterDTO request, Long tenantId, Tenant tenant) {
        String flag = tenant == null ? "ROLE_USER" : "ROLE_TENANT_ADMIN";
        Role role = roles.selectByTenantIdAndFlag(tenant == null ? tenants.getDefaultTenantId() : tenantId, flag);
        if (role == null || !Integer.valueOf(0).equals(role.getStatus())) {
            throw new ValidationException("当前系统未配置可用的注册角色，请联系管理员");
        }
        User user = new User();
        user.setTenantId(tenantId);
        user.setUsername(request.getUsername());
        user.setNickname(request.getNickname().trim());
        user.setPassword(PasswordHelper.hashPassword(request.getPassword().trim()));
        user.setEmail(StrUtil.trim(request.getEmail()));
        user.setPhone(StrUtil.trim(request.getPhone()));
        user.setRole(flag);
        user.setIsRegister(true);
        user.setTotalPoints(0D);
        user = users.createSocialUser(user);
        UserRole membership = new UserRole();
        membership.setTenantId(role.getTenantId());
        membership.setUserId(user.getId());
        membership.setRoleId(role.getId().longValue());
        userRoles.insert(membership);
        if (tenant != null) {
            Dept dept = new Dept();
            dept.setTenantId(tenantId);
            dept.setName(tenant.getName());
            dept.setParentId(0L);
            dept.setAncestors("0");
            dept.setDeptCode("ROOT");
            dept.setDeptType("company");
            dept.setOrderNum(0);
            dept.setStatus(0);
            departments.insert(dept);
            UserDept userDept = new UserDept();
            userDept.setTenantId(tenantId);
            userDept.setUserId(user.getId());
            userDept.setDeptId(dept.getId());
            userDepartments.insert(userDept);
            if (!tenantService.update(new LambdaUpdateWrapper<Tenant>().eq(Tenant::getId, tenantId)
                    .isNull(Tenant::getOwnerUserId).set(Tenant::getOwnerUserId, user.getId()))) {
                throw new ValidationException("企业负责人关联失败，请重试");
            }
        }
        return new RegistrationResult(user.getUsername(), tenant == null ? null : tenant.getTenantCode(),
                tenant != null && policy.isRequireTenantApproval());
    }

    public record RegistrationResult(String username, String tenantCode, boolean pendingApproval) { }
}
