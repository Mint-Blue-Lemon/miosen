package com.eighteenChen.framework.security.context;

import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.security.token.JwtAuthenticationToken;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * 安全工具类 — 从 SecurityContext 获取当前登录用户
 *
 * 认证信息由 JwtAuthenticationFilter 设置：
 * - 网关模式：从 Gateway Header（X-User-Id 等）构建轻量 LoginUser
 * - 单体模式：本地验证 JWT + Redis 加载完整 LoginUser
 */
@Slf4j
public class SecurityUtils {

    public static String getUserName() {
        LoginUser user = getCheckUser();
        return user != null ? user.getUsername() : null;
    }

    public static Long getUserId() {
        LoginUser user = getCheckUser();
        return user != null ? user.getId() : null;
    }

    public static LoginUser getSysUser() {
        return getCheckUser();
    }

    public static String getRole() {
        LoginUser user = getCheckUser();
        return user != null ? user.getRole() : null;
    }

    /**
     * 获取当前登录用户（从 SecurityContext 读取）
     */
    public static LoginUser getCheckUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth instanceof JwtAuthenticationToken jwtAuth && jwtAuth.isAuthenticated()) {
            return jwtAuth.getLoginUser();
        }
        return null;
    }

    /**
     * 清除当前线程的用户信息
     */
    public static void clearUser() {
        SecurityContextHolder.clearContext();
    }
}
