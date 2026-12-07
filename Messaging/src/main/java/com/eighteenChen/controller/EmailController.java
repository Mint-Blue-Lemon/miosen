package com.eighteenChen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import com.eighteenChen.service.EmailVerificationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("email/code")
@RequiresInternalService
@Tag(name = "邮箱验证码")
public class EmailController {
    private final EmailVerificationService verification;

    public EmailController(EmailVerificationService verification) {
        this.verification = verification;
    }

    @Operation(summary = "发送邮箱验证码")
    @GetMapping({"activation/{username}/{email}", "generate/{username}/{email}"})
    public Result sendCode(@PathVariable String username, @PathVariable String email) {
        return verification.sendCode(username, email);
    }

    @Operation(summary = "核销邮箱验证码")
    @GetMapping("checking/{username}/{email}/{value}")
    public String verifyCode(@PathVariable String username, @PathVariable String email, @PathVariable String value) {
        return verification.verifyCode(username, email, value);
    }
}
