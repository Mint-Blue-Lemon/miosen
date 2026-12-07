package com.eighteenChen.service;

import com.eighteenChen.Information;
import com.eighteenChen.config.AuthSmsProperties;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.redis.VerificationCodeStore;
import com.eighteenChen.framework.common.response.AliyunCode;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.common.util.validate.ValidateUtils;
import org.springframework.stereotype.Service;

/** 新设备登录短信码下发与核销，仅允许可信内部服务调用。 */
@Service
public class SmsVerificationService {
    private final VerificationCodeStore codes;
    private final AuthSmsProperties smsProperties;

    public SmsVerificationService(VerificationCodeStore codes, AuthSmsProperties smsProperties) {
        this.codes = codes;
        this.smsProperties = smsProperties;
    }

    public Result sendCode(String value) {
        String phone = value == null ? "" : value.trim();
        if (!ValidateUtils.isMobile(phone)) {
            throw new ValidationException(Constants.CODE_701, "手机号格式有误");
        }
        String key = loginKey(phone);
        codes.send(key, key, "短信", code -> {
            Information information = new Information();
            information.setPhoneNumbers(phone);
            information.setParam(code);
            smsProperties.applyTo(information);
            return AliyunCode.sending(information);
        });
        return Result.success();
    }

    public String verifyCode(String key, String value) {
        String phone = key == null ? "" : key.trim();
        return ValidateUtils.isMobile(phone) ? codes.verify(loginKey(phone), value) : "验证码不正确";
    }

    private String loginKey(String phone) {
        return "code:sms:device-login:{" + phone + "}:";
    }
}
