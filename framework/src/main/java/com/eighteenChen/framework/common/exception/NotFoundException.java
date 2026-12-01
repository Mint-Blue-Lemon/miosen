package com.eighteenChen.framework.common.exception;

import com.eighteenChen.framework.common.response.Constants;
import lombok.Getter;

/**
 * 资源不存在异常（404）
 * 用于：数据查询为空、实体不存在等场景
 */
@Getter
public class NotFoundException extends RuntimeException {
    private final Integer code;

    public NotFoundException(String msg) {
        super(msg);
        this.code = Constants.CODE_404;
    }

    public NotFoundException(Integer code, String msg) {
        super(msg);
        this.code = code;
    }
}
