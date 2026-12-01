package com.eighteenChen;

import lombok.Data;

/**
 * 短信业务实体类
 */
@Data
public class Information {
    /**
     *  短信模板
     */
    private String code="SMS_460715012";
    /**
     * 手机号
     */
    private String phoneNumbers;
    /**
     * 短信抬头
     */
    private String  SignName="Miosen";
    /**
     * 验证码
     */
    private String Param;

    /** 完整的短信服务商模板参数 JSON。 */
    private String templateParamJson;
}
