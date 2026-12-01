package com.eighteenChen.framework.common.exception;

import com.eighteenChen.framework.common.response.Constants;
import lombok.Getter;

@Getter
public class BeanConvertException extends RuntimeException {
    private final Integer code;

    public BeanConvertException(String message) {
        super(message);
        this.code = Constants.CODE_500;
    }

    public BeanConvertException(Integer code, String message) {
        super(message);
        this.code = code;
    }
}
