package com.eighteenChen.framework.common.exception;

import com.eighteenChen.framework.common.response.Constants;
import lombok.Getter;

/**
 * 权限不足异常（403）
 * 用于：无权限访问、角色不匹配等场景
 */
@Getter
public class ForbiddenException extends RuntimeException {
    private final Integer code;

    public ForbiddenException(String msg) {
        super(msg);
        this.code = Constants.CODE_403;
    }

    public ForbiddenException(Integer code, String msg) {
        super(msg);
        this.code = code;
    }
}
