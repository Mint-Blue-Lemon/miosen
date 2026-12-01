package com.eighteenChen.framework.common.exception;

import com.eighteenChen.framework.common.response.Constants;
import lombok.Getter;

/**
 * 自定义业务异常
 */
@Getter
public class BusinessException extends RuntimeException {
    private Integer code;

    public BusinessException(String msg) {
        super(msg);
        this.code = Constants.CODE_800;
    }

    public BusinessException(Integer code, String msg) {
        super(msg);
        this.code = code;
    }

}
