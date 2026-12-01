package com.eighteenChen;

import lombok.Data;

/**
 * 门户向业务系统交接登录态时使用的请求参数。
 */
@Data
public class AuthHandoffRequest {

    /** 门户当前持有的 Access Token。 */
    private String accessToken;

    /** 门户当前持有的 Refresh Token，用于校验会话归属。 */
    private String refreshToken;
}
