package com.eighteenChen;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

/**
 * 长短令牌响应 DTO
 * 登录和刷新接口返回双Token
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class TokenResponse {

    /**
     * 访问令牌（JWT格式，短有效期）
     */
    private String accessToken;

    /**
     * 刷新令牌（UUID格式，长有效期）
     */
    private String refreshToken;

    /**
     * 访问令牌过期时间（秒）
     */
    private Long expiresIn;

    /**
     * 令牌类型，固定值 "Bearer"
     */
    private String tokenType = "Bearer";

    public TokenResponse(String accessToken, String refreshToken, Long expiresIn) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.expiresIn = expiresIn;
        this.tokenType = "Bearer";
    }
}
