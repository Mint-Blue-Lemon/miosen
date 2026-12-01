package com.eighteenChen.framework.common.exception;

import com.eighteenChen.framework.common.response.Constants;
import lombok.Getter;

/**
 * 请求频率限制异常（429）
 * 用于：验证码发送过于频繁、API调用限流等场景
 */
@Getter
public class RateLimitException extends RuntimeException {
    private final Integer code;

    public RateLimitException(String msg) {
        super(msg);
        this.code = Constants.CODE_429;
    }

    public RateLimitException(Integer code, String msg) {
        super(msg);
        this.code = code;
    }
}
