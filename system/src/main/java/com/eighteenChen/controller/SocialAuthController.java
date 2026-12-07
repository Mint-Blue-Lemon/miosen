package com.eighteenChen.controller;

import cn.hutool.core.util.StrUtil;
import com.eighteenChen.AuthEntity.dto.SocialAcceptInvitationDTO;
import com.eighteenChen.AuthEntity.dto.SocialBindDTO;
import com.eighteenChen.AuthEntity.dto.SocialCompleteProfileDTO;
import com.eighteenChen.AuthEntity.dto.SocialRegisterTenantDTO;
import com.eighteenChen.AuthEntity.dto.SocialRegisterUserDTO;
import com.eighteenChen.AuthEntity.dto.SocialUnbindDTO;
import com.eighteenChen.AuthEntity.dto.TenantInvitationCreateDTO;
import com.eighteenChen.Config.RegistrationProperties;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.security.annotation.PublicApi;
import com.eighteenChen.framework.web.aspect.DeviceAspect;
import com.eighteenChen.framework.web.aspect.IpAspect;
import com.eighteenChen.service.ISocialAuthService;
import com.eighteenChen.service.social.SocialStateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.view.RedirectView;

@Tag(name = "第三方登录")
@RestController
@RequestMapping("/social")
public class SocialAuthController {

    @Resource
    private ISocialAuthService socialAuthService;

    @Resource
    private SocialStateService socialStateService;

    @Resource
    private RegistrationProperties registrationProperties;

    @Operation(summary = "查询启用的第三方登录方式")
    @GetMapping("/providers")
    public Result providers() {
        return Result.success(socialAuthService.listEnabledProviders());
    }

    @Operation(summary = "获取第三方授权地址")
    @GetMapping("/authorize/{providerType}")
    public Result authorize(@PathVariable String providerType,
                            @RequestParam(defaultValue = "admin-web") String clientType,
                            @RequestParam(required = false) String tenantCode) {
        return Result.success(socialAuthService.buildAuthorizeUrl(providerType, clientType, tenantCode));
    }

    @Operation(summary = "获取当前用户绑定第三方账号的授权地址")
    @PostMapping("/bind-authorize/{providerType}")
    public Result bindAuthorize(@PathVariable String providerType,
                                @RequestParam(defaultValue = "admin-web") String clientType) {
        return Result.success(socialAuthService.buildBindAuthorizeUrl(providerType, clientType));
    }

    @Operation(summary = "第三方登录或绑定回调")
    @GetMapping("/callback/{providerType}")
    public RedirectView callback(@PathVariable String providerType,
                                 @RequestParam(required = false) String code,
                                 @RequestParam(name = "auth_code", required = false) String authCode,
                                 @RequestParam(required = false) String state,
                                 @RequestParam(required = false) String error,
                                 @RequestParam(name = "error_description", required = false) String errorDescription,
                                 @RequestParam(name = "error_msg", required = false) String errorMessage,
                                 HttpServletResponse response) {
        privateResponse(response);
        String authorizationCode = StrUtil.blankToDefault(code, authCode);
        String redirectUrl;
        if (StrUtil.isNotBlank(error) || StrUtil.isBlank(authorizationCode) || StrUtil.isBlank(state)) {
            String callbackError = StrUtil.blankToDefault(error, "authorization_failed");
            String callbackMessage = StrUtil.blankToDefault(errorDescription,
                    StrUtil.blankToDefault(errorMessage, "第三方平台未返回授权码"));
            redirectUrl = socialAuthService.buildCallbackErrorRedirect(
                    providerType, state, callbackError, callbackMessage);
        } else {
            redirectUrl = socialAuthService.handleCallback(providerType, authorizationCode, state,
                    DeviceAspect.getDevice(), IpAspect.getIp()).getRedirectUrl();
        }
        return redirect(redirectUrl);
    }

    @Operation(summary = "兑换第三方登录凭证")
    @PostMapping("/exchange")
    @PublicApi("第三方回跳凭证仅限原设备及来源一次性兑换")
    public Result exchange(@RequestBody LoginTicket request, HttpServletResponse response) {
        privateResponse(response);
        if (!registrationProperties.isSocialEnabled()) {
            throw new ForbiddenException(Constants.CODE_403, "第三方登录已关闭");
        }
        return Result.success(socialStateService.exchangeLoginTicket(request.ticket(),
                DeviceAspect.getDevice(), IpAspect.getIp()));
    }

    public record LoginTicket(String ticket) {
    }

    private void privateResponse(HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("Referrer-Policy", "no-referrer");
    }

    private RedirectView redirect(String redirectUrl) {
        RedirectView redirectView = new RedirectView(redirectUrl);
        redirectView.setExposeModelAttributes(false);
        return redirectView;
    }

    @Operation(summary = "读取第三方账号引导上下文")
    @GetMapping("/onboarding")
    public Result onboarding(@RequestParam String bindToken) {
        return Result.success(socialAuthService.getOnboarding(bindToken));
    }

    @Operation(summary = "绑定已有本地账号")
    @OperationLog(title = "第三方登录", businessType = "UPDATE", saveParam = false, saveResult = false)
    @PostMapping("/bind")
    public Result bind(@RequestBody @Valid SocialBindDTO request) {
        return Result.success(socialAuthService.bindExistingUser(request,
                DeviceAspect.getDevice(), IpAspect.getIp()));
    }

    @Operation(summary = "通过第三方身份创建企业和管理员账号")
    @OperationLog(title = "第三方企业注册", businessType = "INSERT", saveParam = false, saveResult = false)
    @PostMapping("/register-tenant")
    public Result registerTenant(@RequestBody @Valid SocialRegisterTenantDTO request) {
        return Result.success(socialAuthService.registerTenant(request,
                DeviceAspect.getDevice(), IpAspect.getIp()));
    }

    @Operation(summary = "通过第三方身份创建普通账号")
    @OperationLog(title = "第三方账号注册", businessType = "INSERT", saveParam = false, saveResult = false)
    @PostMapping("/register-user")
    public Result registerUser(@RequestBody @Valid SocialRegisterUserDTO request) {
        return Result.success(socialAuthService.registerUser(request,
                DeviceAspect.getDevice(), IpAspect.getIp()));
    }

    @Operation(summary = "通过邀请码加入企业")
    @OperationLog(title = "第三方邀请注册", businessType = "INSERT", saveParam = false, saveResult = false)
    @PostMapping("/accept-invitation")
    public Result acceptInvitation(@RequestBody @Valid SocialAcceptInvitationDTO request) {
        return Result.success(socialAuthService.acceptInvitation(request,
                DeviceAspect.getDevice(), IpAspect.getIp()));
    }

    @Operation(summary = "创建企业邀请码")
    @OperationLog(title = "企业成员邀请", businessType = "INSERT", saveParam = false, saveResult = false)
    @PostMapping("/invitations")
    public Result createInvitation(@RequestBody @Valid TenantInvitationCreateDTO request) {
        return Result.success(socialAuthService.createInvitation(request));
    }

    @Operation(summary = "完善当前用户个人信息")
    @OperationLog(title = "个人信息", businessType = "UPDATE")
    @PostMapping("/complete-profile")
    public Result completeProfile(@RequestBody @Valid SocialCompleteProfileDTO request) {
        socialAuthService.completeProfile(request);
        return Result.success();
    }

    @Operation(summary = "查询当前用户绑定的第三方账号")
    @GetMapping("/bindings")
    public Result bindings() {
        return Result.success(socialAuthService.listCurrentUserBindings());
    }

    @Operation(summary = "解绑第三方账号")
    @OperationLog(title = "第三方登录", businessType = "UPDATE")
    @PostMapping("/unbind")
    public Result unbind(@RequestBody @Valid SocialUnbindDTO request) {
        socialAuthService.unbindCurrentUser(request);
        return Result.success();
    }
}
