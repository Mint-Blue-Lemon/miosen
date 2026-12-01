package com.eighteenChen.service.impl.social;

import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.eighteenChen.AuthEntity.dto.SocialAcceptInvitationDTO;
import com.eighteenChen.AuthEntity.dto.SocialBindDTO;
import com.eighteenChen.AuthEntity.dto.SocialCompleteProfileDTO;
import com.eighteenChen.AuthEntity.dto.SocialRegisterTenantDTO;
import com.eighteenChen.AuthEntity.dto.SocialRegisterUserDTO;
import com.eighteenChen.AuthEntity.dto.SocialUnbindDTO;
import com.eighteenChen.AuthEntity.dto.TenantInvitationCreateDTO;
import com.eighteenChen.AuthEntity.social.SocialProvider;
import com.eighteenChen.AuthEntity.social.SocialTenantRegistration;
import com.eighteenChen.AuthEntity.social.TenantInvitation;
import com.eighteenChen.AuthEntity.social.UserSocial;
import com.eighteenChen.AuthEntity.vo.SocialAuthorizeVO;
import com.eighteenChen.AuthEntity.vo.SocialBindingVO;
import com.eighteenChen.AuthEntity.vo.SocialCallbackResultVO;
import com.eighteenChen.AuthEntity.vo.SocialOnboardingVO;
import com.eighteenChen.AuthEntity.vo.SocialProviderVO;
import com.eighteenChen.AuthEntity.vo.SocialTokenResult;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import com.eighteenChen.LoginUser;
import com.eighteenChen.LoginVO;
import com.eighteenChen.TokenResponse;
import com.eighteenChen.UserEntity.Dept;
import com.eighteenChen.UserEntity.Role;
import com.eighteenChen.UserEntity.Tenant;
import com.eighteenChen.UserEntity.User;
import com.eighteenChen.UserEntity.UserDept;
import com.eighteenChen.UserEntity.UserRole;
import com.eighteenChen.UserEntity.dto.TenantSaveDTO;
import com.eighteenChen.Config.RegistrationProperties;
import com.eighteenChen.Config.SocialAuthProperties;
import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.common.exception.ServiceException;
import com.eighteenChen.framework.common.exception.UnauthorizedException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.feign.client.GetTokenClient;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.mapper.DeptMapper;
import com.eighteenChen.mapper.RoleMapper;
import com.eighteenChen.mapper.SocialProviderMapper;
import com.eighteenChen.mapper.SocialTenantRegistrationMapper;
import com.eighteenChen.mapper.TenantInvitationMapper;
import com.eighteenChen.mapper.UserDeptMapper;
import com.eighteenChen.mapper.UserMapper;
import com.eighteenChen.mapper.UserRoleMapper;
import com.eighteenChen.service.ISocialAuthService;
import com.eighteenChen.service.ITenantService;
import com.eighteenChen.service.IUserService;
import com.eighteenChen.service.social.SocialBindingService;
import com.eighteenChen.service.social.SocialStateService;
import com.eighteenChen.social.SocialProviderClient;
import com.eighteenChen.social.SocialProviderFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

@Service
public class SocialAuthServiceImpl implements ISocialAuthService {

    private static final String ACTION_BIND_ACCOUNT = "BIND_EXISTING_ACCOUNT";
    private static final String ACTION_CREATE_TENANT = "CREATE_TENANT";
    private static final String ACTION_REGISTER_USER = "REGISTER_USER";
    private static final String ACTION_ACCEPT_INVITATION = "ACCEPT_INVITATION";
    private static final String ROLE_TENANT_ADMIN = "ROLE_TENANT_ADMIN";
    private static final String ROLE_USER = "ROLE_USER";
    private static final Set<String> INVITABLE_ROLE_FLAGS = Set.of(ROLE_USER, ROLE_TENANT_ADMIN);

    private final SocialProviderMapper socialProviderMapper;
    private final UserMapper userMapper;
    private final IUserService userService;
    private final SocialProviderFactory socialProviderFactory;
    private final SocialStateService socialStateService;
    private final SocialBindingService socialBindingService;
    private final GetTokenClient getTokenClient;
    private final ITenantService tenantService;
    private final TenantProperties tenantProperties;
    private final RegistrationProperties registrationProperties;
    private final SocialAuthProperties socialAuthProperties;
    private final DeptMapper deptMapper;
    private final RoleMapper roleMapper;
    private final UserRoleMapper userRoleMapper;
    private final UserDeptMapper userDeptMapper;
    private final TenantInvitationMapper tenantInvitationMapper;
    private final SocialTenantRegistrationMapper socialTenantRegistrationMapper;

    public SocialAuthServiceImpl(SocialProviderMapper socialProviderMapper,
                                 UserMapper userMapper,
                                 IUserService userService,
                                 SocialProviderFactory socialProviderFactory,
                                 SocialStateService socialStateService,
                                 SocialBindingService socialBindingService,
                                 GetTokenClient getTokenClient,
                                 ITenantService tenantService,
                                 TenantProperties tenantProperties,
                                 RegistrationProperties registrationProperties,
                                 SocialAuthProperties socialAuthProperties,
                                 DeptMapper deptMapper,
                                 RoleMapper roleMapper,
                                 UserRoleMapper userRoleMapper,
                                 UserDeptMapper userDeptMapper,
                                 TenantInvitationMapper tenantInvitationMapper,
                                 SocialTenantRegistrationMapper socialTenantRegistrationMapper) {
        this.socialProviderMapper = socialProviderMapper;
        this.userMapper = userMapper;
        this.userService = userService;
        this.socialProviderFactory = socialProviderFactory;
        this.socialStateService = socialStateService;
        this.socialBindingService = socialBindingService;
        this.getTokenClient = getTokenClient;
        this.tenantService = tenantService;
        this.tenantProperties = tenantProperties;
        this.registrationProperties = registrationProperties;
        this.socialAuthProperties = socialAuthProperties;
        this.deptMapper = deptMapper;
        this.roleMapper = roleMapper;
        this.userRoleMapper = userRoleMapper;
        this.userDeptMapper = userDeptMapper;
        this.tenantInvitationMapper = tenantInvitationMapper;
        this.socialTenantRegistrationMapper = socialTenantRegistrationMapper;
    }

    @Override
    public List<SocialProviderVO> listEnabledProviders() {
        if (!registrationProperties.isSocialEnabled()) {
            return Collections.emptyList();
        }
        List<SocialProviderVO> result = new ArrayList<>();
        for (SocialProvider provider : socialProviderMapper.selectEnabledList()) {
            SocialProviderVO vo = new SocialProviderVO();
            vo.setProviderType(provider.getProviderType());
            vo.setProviderName(provider.getProviderName());
            vo.setIcon(provider.getProviderType().toLowerCase(Locale.ROOT).replace('_', '-'));
            vo.setAuthorizeMode("REDIRECT");
            result.add(vo);
        }
        return result;
    }

    @Override
    public SocialAuthorizeVO buildAuthorizeUrl(String providerType, String clientType, String tenantCode) {
        requireSocialEnabled();
        SocialProvider provider = getEnabledProvider(providerType);
        Long tenantId = resolveOptionalTenantId(tenantCode);
        String normalizedClientType = StrUtil.blankToDefault(clientType, "admin-web");
        String state = socialStateService.createState(providerType, normalizedClientType, tenantId);
        SocialProviderClient providerClient = socialProviderFactory.getProvider(providerType);
        SocialAuthorizeVO vo = new SocialAuthorizeVO();
        vo.setProviderType(providerType);
        vo.setAuthorizeUrl(providerClient.buildAuthorizeUrl(provider, state, normalizedClientType));
        return vo;
    }

    @Override
    public SocialAuthorizeVO buildBindAuthorizeUrl(String providerType, String clientType) {
        requireSocialEnabled();
        LoginUser currentUser = requireCurrentUser();
        SocialProvider provider = getEnabledProvider(providerType);
        String normalizedClientType = StrUtil.blankToDefault(clientType, "admin-web");
        Long tenantId = tenantProperties.isEnabled() ? currentUser.getTenantId() : null;
        if (tenantProperties.isEnabled() && tenantId == null) {
            throw new ValidationException(Constants.CODE_700, "当前登录用户缺少租户上下文");
        }
        String state = socialStateService.createBindingState(
                providerType, normalizedClientType, tenantId, currentUser.getId());
        SocialProviderClient providerClient = socialProviderFactory.getProvider(providerType);
        SocialAuthorizeVO vo = new SocialAuthorizeVO();
        vo.setProviderType(providerType);
        vo.setAuthorizeUrl(providerClient.buildAuthorizeUrl(provider, state, normalizedClientType));
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SocialCallbackResultVO handleCallback(String providerType, String code, String state, String device, String ip) {
        requireSocialEnabled();
        if (StrUtil.isBlank(code) || StrUtil.isBlank(state)) {
            throw new ValidationException(Constants.CODE_700, "回调参数不完整");
        }
        SocialProvider provider = getEnabledProvider(providerType);
        SocialStateService.SocialLoginContext loginContext =
                socialStateService.validateAndConsumeState(providerType, state);
        SocialProviderClient providerClient = socialProviderFactory.getProvider(providerType);
        SocialTokenResult tokenResult = providerClient.exchangeToken(provider, code);
        SocialUserProfile profile = providerClient.fetchUserProfile(provider, tokenResult);

        if (loginContext.isBinding()) {
            return bindAuthorizedUser(loginContext, profile, ip);
        }

        if (!tenantProperties.isEnabled() || loginContext.tenantId() != null) {
            SocialCallbackResultVO loginResult = TenantUtils.withTenantId(loginContext.tenantId(), () ->
                    tryLoginBoundUser(providerType, profile, device, ip, loginContext.clientType()));
            if (loginResult != null) {
                return loginResult;
            }
        }

        String bindToken = socialStateService.createBindToken(
                providerType, loginContext.clientType(), loginContext.tenantId(), profile);
        SocialOnboardingVO onboarding = buildOnboarding(bindToken,
                new SocialStateService.SocialBindContext(loginContext.clientType(), loginContext.tenantId(), profile));
        SocialCallbackResultVO result = new SocialCallbackResultVO();
        result.setStatus("NEED_ONBOARDING");
        result.setClientType(loginContext.clientType());
        result.setBindToken(bindToken);
        result.setAllowedActions(onboarding.getAllowedActions());
        result.setProviderProfile(onboarding.getProviderProfile());
        result.setRedirectUrl(buildFrontendRedirectUrl(loginContext.clientType(),
                "bindToken=" + encodeQueryValue(bindToken)
                        + "&providerType=" + encodeQueryValue(providerType)));
        return result;
    }

    @Override
    public String buildCallbackErrorRedirect(String providerType, String state,
                                             String error, String errorDescription) {
        requireSocialEnabled();
        String clientType = "admin-web";
        boolean bindingCallback = false;
        String normalizedError = StrUtil.blankToDefault(error, "authorization_failed");
        String normalizedMessage = StrUtil.blankToDefault(errorDescription,
                "第三方授权未完成");

        if (StrUtil.isBlank(state)) {
            normalizedError = "missing_state";
            normalizedMessage = "第三方授权回调缺少 state";
        } else {
            try {
                SocialStateService.SocialLoginContext loginContext =
                        socialStateService.validateAndConsumeState(providerType, state);
                clientType = StrUtil.blankToDefault(loginContext.clientType(), "admin-web");
                bindingCallback = loginContext.isBinding();
            } catch (UnauthorizedException ex) {
                normalizedError = "invalid_state";
                normalizedMessage = ex.getMessage();
            }
        }

        String queryString = "error=" + encodeQueryValue(normalizedError)
                + "&message=" + encodeQueryValue(normalizedMessage)
                + "&providerType=" + encodeQueryValue(providerType);
        if (bindingCallback) {
            queryString += "&action=BIND";
        }
        return buildFrontendRedirectUrl(clientType, queryString);
    }

    @Override
    public SocialOnboardingVO getOnboarding(String bindToken) {
        requireSocialEnabled();
        return buildOnboarding(bindToken, socialStateService.inspectBindToken(bindToken));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SocialCallbackResultVO bindExistingUser(SocialBindDTO request, String device, String ip) {
        return withLockedBindToken(request.getBindToken(), bindContext -> {
            Long tenantId = resolveBindingTenantId(bindContext.tenantId(), request.getTenantCode());
            return TenantUtils.withTenantId(tenantId, () -> {
                User user = userService.validateLocalAccount(
                        request.getUsername(), request.getPassword(), tenantId);
                ensureSocialIdentityAvailable(bindContext.profile());
                socialBindingService.bindUser(user.getId(), bindContext.profile(), ip);
                return buildLoginSuccessResult(user, device, ip, bindContext.clientType());
            });
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SocialCallbackResultVO registerTenant(SocialRegisterTenantDTO request, String device, String ip) {
        requireRegistrationEnabled();
        if (!tenantProperties.isEnabled() || !registrationProperties.isTenantSelfServiceEnabled()) {
            throw new ForbiddenException(Constants.CODE_403, "当前系统未开放企业自助注册");
        }
        validateNestedBindToken(request.getBindToken(), request.getUser());
        return withLockedBindToken(request.getBindToken(), bindContext -> {
            if (bindContext.tenantId() != null) {
                throw new ValidationException(Constants.CODE_700, "已指定企业的授权不能用于创建新企业");
            }
            validateContactPolicy(request.getUser(), bindContext.profile());
            TenantSaveDTO tenantRequest = new TenantSaveDTO();
            tenantRequest.setTenantCode(request.getTenantCode());
            tenantRequest.setName(request.getTenantName());
            tenantRequest.setContactName(request.getUser().getNickname());
            tenantRequest.setContactPhone(request.getUser().getPhone());
            Tenant tenant = tenantService.addSelfServiceTenant(
                    tenantRequest, registrationProperties.isRequireTenantApproval());

            try {
                SocialTenantRegistration marker = new SocialTenantRegistration();
                marker.setProviderType(bindContext.profile().getProviderType());
                marker.setProviderUserId(bindContext.profile().getProviderUserId());
                marker.setTenantId(tenant.getId());
                marker.setCreateTime(new Date());
                socialTenantRegistrationMapper.insert(marker);
            } catch (DataIntegrityViolationException ex) {
                throw new ValidationException(Constants.CODE_600, "该第三方身份已经创建过企业");
            }

            return TenantUtils.withTenantId(tenant.getId(), () -> {
                Role tenantAdminRole = requireRole(ROLE_TENANT_ADMIN);
                Dept rootDept = createRootDepartment(tenant, request.getUser());
                User user = createUser(request.getUser(), bindContext.profile(), tenant.getId(), tenantAdminRole.getFlag());
                if (!tenantService.update(new LambdaUpdateWrapper<Tenant>()
                        .eq(Tenant::getId, tenant.getId()).isNull(Tenant::getOwnerUserId)
                        .set(Tenant::getOwnerUserId, user.getId()))) {
                    throw new ValidationException("企业负责人关联失败，请重试");
                }
                bindRoleAndDepartment(user.getId(), tenantAdminRole, rootDept.getId());
                socialBindingService.bindUser(user.getId(), bindContext.profile(), ip);

                if (registrationProperties.isRequireTenantApproval()) {
                    SocialCallbackResultVO result = new SocialCallbackResultVO();
                    result.setStatus("TENANT_PENDING_APPROVAL");
                    result.setClientType(bindContext.clientType());
                    result.setProfileRequired(false);
                    return result;
                }
                return buildLoginSuccessResult(user, device, ip, bindContext.clientType());
            });
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SocialCallbackResultVO registerUser(SocialRegisterUserDTO request, String device, String ip) {
        requireRegistrationEnabled();
        if (tenantProperties.isEnabled()) {
            throw new ForbiddenException(Constants.CODE_403, "多租户模式下请创建企业或使用邀请码加入企业");
        }
        return withLockedBindToken(request.getBindToken(), bindContext -> {
            validateContactPolicy(request, bindContext.profile());
            return TenantUtils.withTenantId(null, () -> {
                Role userRole = requireRole(ROLE_USER);
                User user = createUser(request, bindContext.profile(), null, userRole.getFlag());
                bindRoleAndDepartment(user.getId(), userRole, null);
                socialBindingService.bindUser(user.getId(), bindContext.profile(), ip);
                return buildLoginSuccessResult(user, device, ip, bindContext.clientType());
            });
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SocialCallbackResultVO acceptInvitation(SocialAcceptInvitationDTO request, String device, String ip) {
        requireRegistrationEnabled();
        if (!tenantProperties.isEnabled() || !registrationProperties.isInvitationEnabled()) {
            throw new ForbiddenException(Constants.CODE_403, "当前系统未开放企业邀请注册");
        }
        validateNestedBindToken(request.getBindToken(), request.getUser());
        return withLockedBindToken(request.getBindToken(), bindContext -> {
            TenantInvitation invitation = findInvitation(request.getInvitationCode());
            validateInvitation(invitation);
            Tenant tenant = tenantService.getActiveTenantForLogin(invitation.getTenantId());
            validateContactPolicy(request.getUser(), bindContext.profile());

            return TenantUtils.withTenantId(tenant.getId(), () -> {
                ensureSocialIdentityAvailable(bindContext.profile());
                Role role = roleMapper.selectById(invitation.getRoleId());
                if (role == null || Integer.valueOf(1).equals(role.getStatus())) {
                    throw new ValidationException(Constants.CODE_600, "邀请码对应的角色不可用");
                }
                validateInvitableRole(role.getFlag());
                User user = createUser(request.getUser(), bindContext.profile(), tenant.getId(), role.getFlag());
                bindRoleAndDepartment(user.getId(), role, invitation.getDeptId());
                socialBindingService.bindUser(user.getId(), bindContext.profile(), ip);
                consumeInvitation(invitation);
                return buildLoginSuccessResult(user, device, ip, bindContext.clientType());
            });
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TenantInvitation createInvitation(TenantInvitationCreateDTO request) {
        if (!tenantProperties.isEnabled() || !registrationProperties.isInvitationEnabled()) {
            throw new ForbiddenException(Constants.CODE_403, "当前系统未开放企业邀请功能");
        }
        LoginUser loginUser = requireCurrentUser();
        Long tenantId = loginUser.getTenantId();
        if (tenantId == null || tenantId <= 0) {
            throw new ValidationException(Constants.CODE_600, "当前登录态缺少企业信息");
        }
        String roleFlag = StrUtil.blankToDefault(request.getRoleFlag(), ROLE_USER);
        validateInvitableRole(roleFlag);
        Role role = requireRole(roleFlag);
        if (request.getDeptId() != null && deptMapper.selectById(request.getDeptId()) == null) {
            throw new ValidationException(Constants.CODE_600, "邀请部门不存在");
        }

        TenantInvitation invitation = new TenantInvitation();
        invitation.setTenantId(tenantId);
        invitation.setInvitationCode(generateInvitationCode());
        invitation.setDeptId(request.getDeptId());
        invitation.setRoleId(Long.valueOf(role.getId()));
        invitation.setMaxUses(request.getMaxUses());
        invitation.setUsedCount(0);
        invitation.setExpireTime(new Date(System.currentTimeMillis() + request.getExpireHours() * 3600_000L));
        invitation.setStatus(0);
        tenantInvitationMapper.insert(invitation);
        return invitation;
    }

    @Override
    public void completeProfile(SocialCompleteProfileDTO request) {
        LoginUser currentUser = requireCurrentUser();
        User user = userMapper.selectById(currentUser.getId());
        if (user == null) {
            throw new ValidationException(Constants.CODE_602, "用户不存在");
        }
        user.setNickname(StrUtil.trim(request.getNickname()));
        user.setEmail(StrUtil.trim(request.getEmail()));
        user.setPhone(StrUtil.trim(request.getPhone()));
        if (StrUtil.isNotBlank(request.getAvatarUrl())) {
            user.setAvatarUrl(request.getAvatarUrl());
        }
        userMapper.updateById(user);
    }

    @Override
    public List<SocialBindingVO> listCurrentUserBindings() {
        LoginUser currentUser = requireCurrentUser();
        List<SocialBindingVO> result = new ArrayList<>();
        for (UserSocial binding : socialBindingService.listByUserId(currentUser.getId())) {
            SocialProvider provider = socialProviderMapper.selectByProviderType(binding.getProviderType());
            SocialBindingVO vo = new SocialBindingVO();
            vo.setId(binding.getId());
            vo.setProviderType(binding.getProviderType());
            vo.setProviderName(provider != null ? provider.getProviderName() : binding.getProviderType());
            vo.setProviderUserId(binding.getProviderUserId());
            vo.setNickname(binding.getNickname());
            vo.setAvatarUrl(binding.getAvatarUrl());
            vo.setEmail(binding.getEmail());
            vo.setMobile(binding.getMobile());
            vo.setBindTime(binding.getBindTime());
            vo.setLastLoginTime(binding.getLastLoginTime());
            result.add(vo);
        }
        return result;
    }

    @Override
    public void unbindCurrentUser(SocialUnbindDTO request) {
        LoginUser currentUser = requireCurrentUser();
        User user = userMapper.selectById(currentUser.getId());
        if (user == null) {
            throw new ValidationException(Constants.CODE_602, "用户不存在");
        }
        socialBindingService.unbindByUserIdAndProviderType(user, request.getProviderType());
    }

    private SocialCallbackResultVO bindAuthorizedUser(SocialStateService.SocialLoginContext loginContext,
                                                          SocialUserProfile profile, String ip) {
        if (loginContext.userId() == null) {
            throw new ValidationException(Constants.CODE_700, "第三方账号绑定状态缺少用户信息");
        }
        return TenantUtils.withTenantId(loginContext.tenantId(), () -> {
            User user = userMapper.selectById(loginContext.userId());
            if (user == null) {
                throw new ValidationException(Constants.CODE_602, "待绑定的本地用户不存在");
            }
            socialBindingService.bindUser(user.getId(), profile, ip);

            SocialCallbackResultVO result = new SocialCallbackResultVO();
            result.setStatus("BIND_SUCCESS");
            result.setClientType(loginContext.clientType());
            result.setProviderProfile(toBindingProfile(profile));
            result.setRedirectUrl(buildFrontendRedirectUrl(loginContext.clientType(),
                    "status=BIND_SUCCESS&providerType=" + encodeQueryValue(profile.getProviderType())));
            return result;
        });
    }

    private SocialCallbackResultVO tryLoginBoundUser(String providerType, SocialUserProfile profile,
                                                      String device, String ip, String clientType) {
        UserSocial binding = socialBindingService.findByProviderIdentity(providerType, profile.getProviderUserId());
        if (binding == null || binding.getUserId() == null
                || !Integer.valueOf(1).equals(binding.getBindStatus())) {
            return null;
        }
        socialBindingService.updateLastLoginInfo(binding.getId(), ip);
        User user = userMapper.selectById(binding.getUserId());
        if (user == null) {
            throw new ValidationException(Constants.CODE_602, "绑定的本地用户不存在");
        }
        return buildLoginSuccessResult(user, device, ip, clientType);
    }

    private SocialOnboardingVO buildOnboarding(String bindToken, SocialStateService.SocialBindContext context) {
        SocialOnboardingVO vo = new SocialOnboardingVO();
        vo.setBindToken(bindToken);
        vo.setTenantEnabled(tenantProperties.isEnabled());
        vo.setTenantContextBound(context.tenantId() != null);
        vo.setRegistrationEnabled(registrationProperties.isEnabled());
        vo.setContactVerificationRequired(registrationProperties.isRequireContactVerification());
        vo.setAllowedActions(resolveAllowedActions(context));
        vo.setProviderProfile(toBindingProfile(context.profile()));
        return vo;
    }

    private List<String> resolveAllowedActions(SocialStateService.SocialBindContext context) {
        List<String> actions = new ArrayList<>();
        actions.add(ACTION_BIND_ACCOUNT);
        if (!registrationProperties.isEnabled()) {
            return actions;
        }
        if (!tenantProperties.isEnabled()) {
            actions.add(ACTION_REGISTER_USER);
            return actions;
        }
        if (registrationProperties.isInvitationEnabled()) {
            actions.add(ACTION_ACCEPT_INVITATION);
        }
        if (context.tenantId() == null
                && registrationProperties.isTenantSelfServiceEnabled()) {
            actions.add(ACTION_CREATE_TENANT);
        }
        return actions;
    }

    private SocialBindingVO toBindingProfile(SocialUserProfile profile) {
        SocialBindingVO vo = new SocialBindingVO();
        vo.setProviderType(profile.getProviderType());
        SocialProvider provider = socialProviderMapper.selectByProviderType(profile.getProviderType());
        vo.setProviderName(provider != null ? provider.getProviderName() : profile.getProviderType());
        vo.setProviderUserId(profile.getProviderUserId());
        vo.setNickname(profile.getNickname());
        vo.setAvatarUrl(profile.getAvatarUrl());
        vo.setEmail(profile.getEmail());
        vo.setMobile(profile.getMobile());
        return vo;
    }

    private Long resolveOptionalTenantId(String tenantCode) {
        if (!tenantProperties.isEnabled() || StrUtil.isBlank(tenantCode)) {
            return null;
        }
        return tenantService.getActiveTenantForLogin(tenantCode).getId();
    }

    private Long resolveBindingTenantId(Long contextTenantId, String tenantCode) {
        if (!tenantProperties.isEnabled()) {
            return null;
        }
        if (contextTenantId != null) {
            if (StrUtil.isNotBlank(tenantCode)) {
                Tenant requested = tenantService.getActiveTenantForLogin(tenantCode);
                if (!contextTenantId.equals(requested.getId())) {
                    throw new ValidationException(Constants.CODE_700, "企业编码与授权上下文不一致");
                }
            }
            return contextTenantId;
        }
        return tenantService.getActiveTenantForLogin(tenantCode).getId();
    }

    private User createUser(SocialRegisterUserDTO request, SocialUserProfile profile,
                            Long tenantId, String roleFlag) {
        User user = new User();
        user.setTenantId(tenantId);
        user.setUsername(StrUtil.trim(request.getUsername()));
        user.setPassword(StrUtil.trim(request.getPassword()));
        user.setNickname(firstNonBlank(request.getNickname(), profile.getNickname(), request.getUsername()));
        user.setEmail(firstNonBlank(request.getEmail(), profile.getEmail()));
        user.setPhone(firstNonBlank(request.getPhone(), profile.getMobile()));
        user.setAvatarUrl(profile.getAvatarUrl());
        user.setRole(roleFlag);
        user.setTotalPoints(0D);
        user.setIsRegister(true);
        return userService.createSocialUser(user);
    }

    private Dept createRootDepartment(Tenant tenant, SocialRegisterUserDTO userRequest) {
        Dept dept = new Dept();
        dept.setTenantId(tenant.getId());
        dept.setParentId(0L);
        dept.setAncestors("0");
        dept.setName(tenant.getName());
        dept.setDeptCode("ROOT");
        dept.setDeptType("company");
        dept.setOrderNum(0);
        dept.setLeader(userRequest.getNickname());
        dept.setPhone(userRequest.getPhone());
        dept.setEmail(userRequest.getEmail());
        dept.setStatus(0);
        deptMapper.insert(dept);
        return dept;
    }

    private void bindRoleAndDepartment(Long userId, Role role, Long deptId) {
        UserRole userRole = new UserRole();
        userRole.setUserId(userId);
        userRole.setRoleId(Long.valueOf(role.getId()));
        userRole.setTenantId(role.getTenantId());
        userRoleMapper.insert(userRole);
        if (deptId != null) {
            UserDept userDept = new UserDept();
            userDept.setUserId(userId);
            userDept.setDeptId(deptId);
            userDept.setTenantId(role.getTenantId());
            userDeptMapper.insert(userDept);
        }
    }

    private void validateInvitableRole(String roleFlag) {
        if (!INVITABLE_ROLE_FLAGS.contains(roleFlag)) {
            throw new ValidationException(Constants.CODE_700, "邀请码只能授予普通成员或企业管理员角色");
        }
    }

    private Role requireRole(String roleFlag) {
        Role role = roleMapper.selectOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getFlag, roleFlag)
                .eq(Role::getStatus, 0)
                .last("LIMIT 1"));
        if (role == null) {
            throw new ServiceException(Constants.CODE_500, "系统缺少可用角色配置: " + roleFlag);
        }
        return role;
    }

    private TenantInvitation findInvitation(String invitationCode) {
        String normalizedCode = StrUtil.trim(invitationCode).toUpperCase(Locale.ROOT);
        TenantInvitation invitation = TenantUtils.withoutTenantIsolation(() ->
                tenantInvitationMapper.selectOne(new LambdaQueryWrapper<TenantInvitation>()
                        .eq(TenantInvitation::getInvitationCode, normalizedCode)
                        .eq(TenantInvitation::getIsDeleted, 0)
                        .last("LIMIT 1")));
        if (invitation == null) {
            throw new ValidationException(Constants.CODE_600, "邀请码不存在");
        }
        return invitation;
    }

    private void validateInvitation(TenantInvitation invitation) {
        if (!Integer.valueOf(0).equals(invitation.getStatus())) {
            throw new ValidationException(Constants.CODE_600, "邀请码已失效");
        }
        if (invitation.getExpireTime() != null && invitation.getExpireTime().before(new Date())) {
            throw new ValidationException(Constants.CODE_600, "邀请码已过期");
        }
        if (invitation.getUsedCount() != null && invitation.getMaxUses() != null
                && invitation.getUsedCount() >= invitation.getMaxUses()) {
            throw new ValidationException(Constants.CODE_600, "邀请码使用次数已达上限");
        }
    }

    private void consumeInvitation(TenantInvitation invitation) {
        int nextUsedCount = (invitation.getUsedCount() == null ? 0 : invitation.getUsedCount()) + 1;
        invitation.setUsedCount(nextUsedCount);
        if (invitation.getMaxUses() != null && nextUsedCount >= invitation.getMaxUses()) {
            invitation.setStatus(1);
        }
        if (tenantInvitationMapper.updateById(invitation) != 1) {
            throw new ValidationException(Constants.CODE_600, "邀请码已被其他请求使用，请重试");
        }
    }

    private void ensureSocialIdentityAvailable(SocialUserProfile profile) {
        UserSocial existed = socialBindingService.findByProviderIdentity(
                profile.getProviderType(), profile.getProviderUserId());
        if (existed != null && existed.getUserId() != null) {
            throw new ValidationException(Constants.CODE_600, "该第三方账号已经绑定当前企业中的其他用户");
        }
    }

    private void validateNestedBindToken(String bindToken, SocialRegisterUserDTO userRequest) {
        if (userRequest == null) {
            throw new ValidationException(Constants.CODE_700, "个人信息不能为空");
        }
        if (!StrUtil.equals(bindToken, userRequest.getBindToken())) {
            throw new ValidationException(Constants.CODE_700, "个人信息中的绑定令牌不一致");
        }
    }

    private void validateContactPolicy(SocialRegisterUserDTO request, SocialUserProfile profile) {
        if (!registrationProperties.isRequireContactVerification()) {
            return;
        }
        boolean providerEmailMatches = StrUtil.isNotBlank(request.getEmail())
                && StrUtil.equalsIgnoreCase(StrUtil.trim(request.getEmail()), StrUtil.trim(profile.getEmail()));
        boolean providerMobileMatches = StrUtil.isNotBlank(request.getPhone())
                && StrUtil.equals(StrUtil.trim(request.getPhone()), StrUtil.trim(profile.getMobile()));
        if (!providerEmailMatches && !providerMobileMatches) {
            throw new ValidationException(Constants.CODE_700,
                    "当前注册策略要求使用第三方平台已验证的邮箱或手机号");
        }
    }

    private <T> T withLockedBindToken(String bindToken,
                                      Function<SocialStateService.SocialBindContext, T> action) {
        SocialStateService.SocialBindContext context = socialStateService.lockBindToken(bindToken);
        try {
            T result = action.apply(context);
            consumeBindTokenAfterCommit(bindToken);
            return result;
        } catch (RuntimeException ex) {
            socialStateService.releaseBindToken(bindToken);
            throw ex;
        }
    }

    private void consumeBindTokenAfterCommit(String bindToken) {
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            socialStateService.consumeBindToken(bindToken);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                socialStateService.consumeBindToken(bindToken);
            }

            @Override
            public void afterCompletion(int status) {
                if (status != TransactionSynchronization.STATUS_COMMITTED) {
                    socialStateService.releaseBindToken(bindToken);
                }
            }
        });
    }

    private SocialCallbackResultVO buildLoginSuccessResult(User user, String device, String ip, String clientType) {
        LoginUser loginUser = new LoginUser();
        loginUser.setId(user.getId());
        loginUser.setUsername(user.getUsername());
        loginUser.setNickname(user.getNickname());
        loginUser.setAvatarUrl(user.getAvatarUrl());
        loginUser.setRole(user.getRole());
        List<String> roleFlags = userRoleMapper.selectRoleFlagsByUserId(user.getId(),
                tenantProperties.isEnabled() ? user.getTenantId() : null);
        if (roleFlags == null || roleFlags.isEmpty()) {
            roleFlags = StrUtil.isNotBlank(user.getRole())
                    ? List.of(user.getRole()) : Collections.emptyList();
        }
        loginUser.setRoleFlags(roleFlags);
        Long tenantId = tenantProperties.isEnabled() ? user.getTenantId() : null;
        loginUser.setTenantId(tenantId);
        loginUser.setDevice(device);
        loginUser.setIp(ip);

        Result<?> tokenResult = getTokenClient.login(loginUser);
        if (tokenResult == null || tokenResult.getCode() == null || !Constants.CODE_200.equals(tokenResult.getCode())) {
            throw new ServiceException(tokenResult != null && tokenResult.getCode() != null
                    ? tokenResult.getCode() : Constants.CODE_502,
                    tokenResult != null ? tokenResult.getMsg() : "认证服务调用失败");
        }
        TokenResponse tokenResponse = JSON.parseObject(JSON.toJSONString(tokenResult.getData()), TokenResponse.class);
        if (tokenResponse == null || StrUtil.isBlank(tokenResponse.getAccessToken())) {
            throw new ServiceException(Constants.CODE_502, "认证服务返回 token 为空");
        }

        LoginVO loginVO = new LoginVO();
        loginVO.setId(user.getId());
        loginVO.setUsername(user.getUsername());
        loginVO.setNickname(user.getNickname());
        loginVO.setAvatarUrl(user.getAvatarUrl());
        loginVO.setToken(tokenResponse.getAccessToken());
        loginVO.setRefreshToken(tokenResponse.getRefreshToken());
        loginVO.setExpiresIn(tokenResponse.getExpiresIn());

        boolean profileRequired = isProfileIncomplete(user);
        SocialCallbackResultVO result = new SocialCallbackResultVO();
        result.setStatus("LOGIN_SUCCESS");
        result.setClientType(clientType);
        result.setProfileRequired(profileRequired);
        result.setRedirectUrl(buildFrontendRedirectUrl(clientType,
                "token=" + encodeQueryValue(tokenResponse.getAccessToken())
                        + "&refreshToken=" + encodeQueryValue(tokenResponse.getRefreshToken())
                        + "&expiresIn=" + tokenResponse.getExpiresIn()
                        + "&profileRequired=" + profileRequired));
        result.setLogin(loginVO);
        return result;
    }

    private boolean isProfileIncomplete(User user) {
        return StrUtil.isBlank(user.getNickname())
                || (StrUtil.isBlank(user.getEmail()) && StrUtil.isBlank(user.getPhone()));
    }

    private LoginUser requireCurrentUser() {
        LoginUser currentUser = SecurityUtils.getCheckUser();
        if (currentUser == null) {
            throw new ValidationException(Constants.CODE_1005, "用户未登录");
        }
        return currentUser;
    }

    private void requireSocialEnabled() {
        if (!registrationProperties.isSocialEnabled()) {
            throw new ForbiddenException(Constants.CODE_403, "第三方登录已关闭");
        }
    }

    private void requireRegistrationEnabled() {
        requireSocialEnabled();
        if (!registrationProperties.isEnabled()) {
            throw new ForbiddenException(Constants.CODE_403, "公开注册已关闭");
        }
    }

    private SocialProvider getEnabledProvider(String providerType) {
        SocialProvider provider = socialProviderMapper.selectByProviderType(providerType);
        if (provider == null || provider.getStatus() == null || provider.getStatus() != 1) {
            throw new ValidationException(Constants.CODE_603, "第三方登录方式未启用: " + providerType);
        }
        return provider;
    }

    private String generateInvitationCode() {
        return UUID.randomUUID().toString().replace("-", "")
                .substring(0, 12).toUpperCase(Locale.ROOT);
    }

    private String firstNonBlank(String... values) {
        for (String value : values) {
            if (StrUtil.isNotBlank(value)) {
                return StrUtil.trim(value);
            }
        }
        return null;
    }

    private String buildFrontendRedirectUrl(String clientType, String queryString) {
        String frontendBaseUrl = socialAuthProperties == null
                ? "" : StrUtil.removeSuffix(StrUtil.trim(socialAuthProperties.getFrontendBaseUrl()), "/");
        String path = frontendBaseUrl + "/social/callback";
        if ("admin-web".equalsIgnoreCase(clientType)) {
            return path + "?" + queryString;
        }
        return path + "?clientType=" + encodeQueryValue(clientType) + "&" + queryString;
    }

    private String encodeQueryValue(String value) {
        return URLEncoder.encode(StrUtil.blankToDefault(value, ""), StandardCharsets.UTF_8);
    }
}
