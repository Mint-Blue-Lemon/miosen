package com.eighteenChen;

import lombok.Data;

/**
 * 登录响应 VO — 只返回前端立即需要的字段
 */
@Data
public class LoginVO {

    /** 用户ID */
    private Long id;

    /** 用户名 */
    private String username;

    /** 昵称 */
    private String nickname;

    /** 头像地址 */
    private String avatarUrl;

    /** 访问令牌（JWT）。 */
    private String token;

    /** 刷新令牌（UUID）。 */
    private String refreshToken;

    /** Access Token 过期时间（秒） */
    private Long expiresIn;
}
