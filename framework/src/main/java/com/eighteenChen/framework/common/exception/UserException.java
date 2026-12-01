package com.eighteenChen.framework.common.exception;

import com.alibaba.fastjson2.JSONObject;
import lombok.Getter;

/**
 * 自定义异常
 */
@Getter
public class UserException extends RuntimeException {
    private Integer code;

    private JSONObject data;

    public UserException(Integer code, String msg) {

        super(msg);
        this.code = code;
    }
    public UserException(Integer code, String msg,JSONObject data) {
        super(msg);
        this.data = data;
        this.code = code;
    }

}
