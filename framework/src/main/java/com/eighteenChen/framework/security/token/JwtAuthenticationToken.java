package com.eighteenChen.framework.security.token;

import com.eighteenChen.LoginUser;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.Collections;
import java.util.List;

/**
 * JWT 认证令牌
 * 实现 Spring Security 的 Authentication 接口，持有用户信息
 */
public class JwtAuthenticationToken implements Authentication {

    private Long userId;
    private String role;
    private String roles;
    private LoginUser loginUser;
    private boolean authenticated;

    public JwtAuthenticationToken(Long userId, String role, String roles, LoginUser loginUser) {
        this.userId = userId;
        this.role = role;
        this.roles = roles;
        this.loginUser = loginUser;
        this.authenticated = true;
    }

    public JwtAuthenticationToken() {
        this.authenticated = false;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (roles != null && !roles.isBlank()) {
            return List.of(roles.split(",")).stream()
                    .map(String::trim)
                    .filter(r -> !r.isBlank())
                    .map(this::normalizeAuthority)
                    .map(SimpleGrantedAuthority::new)
                    .toList();
        }
        if (role != null && !role.isBlank()) {
            return Collections.singletonList(new SimpleGrantedAuthority(normalizeAuthority(role)));
        }
        return Collections.emptyList();
    }

    @Override
    public Object getCredentials() {
        return null;
    }

    @Override
    public Object getDetails() {
        return loginUser;
    }

    @Override
    public Object getPrincipal() {
        return userId;
    }

    @Override
    public boolean isAuthenticated() {
        return authenticated;
    }

    @Override
    public void setAuthenticated(boolean isAuthenticated) throws IllegalArgumentException {
        if (isAuthenticated) {
            throw new IllegalArgumentException("Cannot set authenticated to true directly — use constructor");
        }
        this.authenticated = false;
    }

    @Override
    public String getName() {
        return loginUser != null ? loginUser.getUsername() : String.valueOf(userId);
    }

    private String normalizeAuthority(String value) {
        return value.startsWith("ROLE_") ? value : "ROLE_" + value;
    }

    public Long getUserId() {
        return userId;
    }

    public String getRole() {
        return role;
    }

    public String getRoles() {
        return roles;
    }

    public LoginUser getLoginUser() {
        return loginUser;
    }
}
