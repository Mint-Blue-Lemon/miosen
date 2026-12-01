package com.eighteenChen.framework.common.exception;

import com.eighteenChen.framework.common.response.Constants;
import lombok.Getter;

/**
 * 未认证异常（401）
 * 用于：未登录、token失效、token缺失等场景
 */
@Getter
public class UnauthorizedException extends RuntimeException {
    private final Integer code;

    public UnauthorizedException(String msg) {
        super(msg);
        this.code = Constants.CODE_401;
    }

    public UnauthorizedException(Integer code, String msg) {
        super(msg);
        this.code = code;
    }
}
