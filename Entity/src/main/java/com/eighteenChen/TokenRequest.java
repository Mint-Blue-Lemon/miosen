package com.eighteenChen;

import lombok.Data;

/**
 * Token 请求 DTO
 * 用于从 RequestBody 接收 token，避免 URL 参数泄露
 */
@Data
public class TokenRequest {
    private String token;
    private String refreshToken;
}
