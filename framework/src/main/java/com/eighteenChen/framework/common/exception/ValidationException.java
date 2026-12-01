package com.eighteenChen.framework.common.exception;

import com.eighteenChen.framework.common.response.Constants;
import lombok.Getter;

/**
 * 参数校验异常（400）
 * 用于：参数不合法、格式错误、业务规则校验不通过等场景
 */
@Getter
public class ValidationException extends RuntimeException {
    private final Integer code;

    public ValidationException(String msg) {
        super(msg);
        this.code = Constants.CODE_400;
    }

    public ValidationException(Integer code, String msg) {
        super(msg);
        this.code = code;
    }
}
