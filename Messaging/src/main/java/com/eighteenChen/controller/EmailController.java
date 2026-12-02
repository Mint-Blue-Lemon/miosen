package com.eighteenChen.controller;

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
public class EmailController {
    private final EmailVerificationService verification;

    public EmailController(EmailVerificationService verification) {
        this.verification = verification;
    }

    @GetMapping({"activation/{username}/{email}", "generate/{username}/{email}"})
    public Result sendCode(@PathVariable String username, @PathVariable String email) {
        return verification.sendCode(username, email);
    }

    @GetMapping("checking/{username}/{email}/{value}")
    public String verifyCode(@PathVariable String username, @PathVariable String email, @PathVariable String value) {
        return verification.verifyCode(username, email, value);
    }
}
