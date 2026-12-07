package com.eighteenChen.service;

import com.eighteenChen.Notice;
import cn.hutool.crypto.digest.DigestUtil;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.redis.VerificationCodeStore;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.regex.Pattern;

@Service
public class EmailVerificationService {
    private static final Pattern EMAIL = Pattern.compile("^[a-zA-Z0-9_.-]+@[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)*\\.[a-zA-Z0-9]{2,6}$");

    private final EmailService emailService;
    private final VerificationCodeStore codes;

    public EmailVerificationService(EmailService emailService, VerificationCodeStore codes) {
        this.emailService = emailService;
        this.codes = codes;
    }

    public Result sendCode(String username, String email) {
        if (email == null || !EMAIL.matcher(email).matches()) {
            throw new ValidationException(Constants.CODE_701, "邮箱格式有误");
        }
        String key = emailKey(email);
        codes.send(key, key + accountKey(username), "邮箱", code -> {
            Notice notice = new Notice();
            notice.setTitle("Miosen Core 验证码");
            notice.setContent("【Miosen Core】验证码为 " + code);
            return emailService.emailUserNotice(notice, email);
        });
        return Result.success();
    }

    public String verifyCode(String username, String email, String value) {
        if (email == null || !EMAIL.matcher(email).matches()) {
            return "验证码不正确";
        }
        return codes.verify(emailKey(email) + accountKey(username), value);
    }

    private static String emailKey(String email) {
        return "code:email:device-login:{" + DigestUtil.sha256Hex(email.toLowerCase(Locale.ROOT)) + "}:";
    }

    private static String accountKey(String username) {
        return DigestUtil.sha256Hex(username == null ? "" : username) + ":";
    }
}
