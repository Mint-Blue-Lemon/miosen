package com.eighteenChen.controller;

import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import com.eighteenChen.LoginUser;
import com.eighteenChen.TokenRequest;
import com.eighteenChen.TokenResponse;
import com.eighteenChen.service.AuthService;
import com.eighteenChen.framework.common.exception.NotFoundException;
import com.eighteenChen.framework.common.exception.UnauthorizedException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;

/**
 * 认证接口
 * 支持长短令牌机制：Access Token（短有效期）+ Refresh Token（长有效期）
 *
 * @author qiemengyan
 */
@RestController
@Slf4j
@RequestMapping("/auth")
public class AuthController {
    AuthController(){
        log.info("token认证接口加载（支持长短令牌机制）");
    }
    @Resource
    private AuthService authService;

    /**
     * 登录认证接口（返回双Token）
     * @param account 账户实体
     * @return TokenResponse 包含 accessToken 和 refreshToken
     */
    @PostMapping("/login")
    @RequiresInternalService
    public Result<TokenResponse> login(@RequestBody LoginUser account){
        if(account == null) {
            throw new ValidationException(Constants.CODE_700, "认证失败，账户不属于本服务");
        }

        TokenResponse tokenResponse = authService.login(account);
        if(tokenResponse == null){
            throw new NotFoundException("token生成失败");
        }

        return Result.success(tokenResponse);
    }

    /**
     * 验证Access Token是否有效
     */
    @PostMapping("token")
    @RequiresInternalService
    public boolean checkToken(@RequestBody TokenRequest request){
        return authService.validateAccessToken(request.getToken());
    }

    /**
     * 获取用户ID
     */
    @PostMapping("userId")
    @RequiresInternalService
    public Long getUserId(@RequestBody TokenRequest request){
        return authService.getUserIdFromToken(request.getToken());
    }

    /**
     * 获取用户角色
     */
    @PostMapping("role")
    @RequiresInternalService
    public String getRole(@RequestBody TokenRequest request){
        return authService.getRoleFromToken(request.getToken());
    }

    /**
     * 使单个token失效
     */
    @PostMapping("invalidate")
    @RequiresInternalService
    public boolean invalidateToken(@RequestBody TokenRequest request){
        return authService.invalidateToken(request.getToken());
    }

    /**
     * 刷新Access Token（使用Refresh Token，带轮转）
     */
    @PostMapping("refresh")
    public Result<TokenResponse> refreshAccessToken(@RequestBody TokenRequest request){
        TokenResponse tokenResponse = authService.refreshAccessToken(request.getRefreshToken());
        if(tokenResponse == null){
            throw new UnauthorizedException("Refresh Token无效或已过期，请重新登录");
        }
        return Result.success(tokenResponse);
    }

    /**
     * 注销登录（吊销 Access Token 和 Refresh Token）
     */
    @PostMapping("logout")
    public Result<Boolean> logout(@RequestBody TokenRequest request){
        String token = request.getToken();
        if (StrUtil.isBlank(token) && StrUtil.isBlank(request.getRefreshToken())) {
            throw new ValidationException(Constants.CODE_700, "缺少token");
        }
        // Access Token 可能已过期：退出登录应幂等，由 Refresh Token 反查归属用户后吊销全部会话
        authService.invalidateAllTokens(token, request.getRefreshToken());
        return Result.success(true);
    }
}
