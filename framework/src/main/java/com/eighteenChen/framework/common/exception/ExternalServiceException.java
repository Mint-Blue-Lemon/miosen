package com.eighteenChen.framework.common.exception;

import com.eighteenChen.framework.common.response.Constants;
import lombok.Getter;

/**
 * 外部服务调用异常（502）
 * 用于：第三方API调用失败、OSS操作失败、短信发送失败、LLM调用失败等场景
 */
@Getter
public class ExternalServiceException extends RuntimeException {
    private final Integer code;

    public ExternalServiceException(String msg) {
        super(msg);
        this.code = Constants.CODE_502;
    }

    public ExternalServiceException(String serviceName, String msg) {
        super(serviceName + " 调用失败: " + msg);
        this.code = Constants.CODE_502;
    }

    public ExternalServiceException(Integer code, String msg) {
        super(msg);
        this.code = code;
    }
}
