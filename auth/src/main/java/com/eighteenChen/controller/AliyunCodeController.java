package com.eighteenChen.controller;

import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import com.eighteenChen.service.SmsVerificationService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("redis15")
@RequiresInternalService
public class AliyunCodeController {
    private final SmsVerificationService verification;

    public AliyunCodeController(SmsVerificationService verification) {
        this.verification = verification;
    }

    @PostMapping("generate")
    public Result SendingPhoneCode(@RequestParam(value = "value", required = false) String value) {
        return verification.sendCode(value);
    }

    @PostMapping("checking")
    public String GetPhoneCode(@RequestParam("key") String key, @RequestParam("value") String value) {
        return verification.verifyCode(key, value);
    }
}
