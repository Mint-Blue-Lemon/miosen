package com.eighteenChen.service;

import com.eighteenChen.Notice;
import com.eighteenChen.framework.common.exception.ExternalServiceException;
import com.eighteenChen.framework.common.exception.RateLimitException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

@Service
public class EmailVerificationService {
    private static final SecureRandom CODE_RANDOM = new SecureRandom();
    private static final Pattern EMAIL = Pattern.compile("^[a-zA-Z0-9_.-]+@[a-zA-Z0-9-]+(\\.[a-zA-Z0-9-]+)*\\.[a-zA-Z0-9]{2,6}$");

    private final EmailService emailService;
    private final RedisUtils redisUtils;

    public EmailVerificationService(EmailService emailService, RedisUtils redisUtils) {
        this.emailService = emailService;
        this.redisUtils = redisUtils;
    }

    public Result sendCode(String username, String email) {
        if (email == null || !EMAIL.matcher(email).matches()) {
            throw new ValidationException(Constants.CODE_701, "邮箱格式有误");
        }
        String key = codeKey(username, email);
        Long expire = redisUtils.getExpire(key);
        if (expire != null && expire >= 238) {
            throw new RateLimitException(Constants.CODE_1000, "距离上次发送时间小于1分钟");
        }
        String code = String.valueOf(CODE_RANDOM.nextInt(900000) + 100000);
        Notice notice = new Notice();
        notice.setTitle("Miosen Core 验证码");
        notice.setContent("【Miosen Core】验证码为 " + code);
        if (!emailService.emailUserNotice(notice, email)) {
            throw new ExternalServiceException("邮箱", "验证码发送失败");
        }
        redisUtils.setEx(key, code, 60, TimeUnit.MINUTES);
        return Result.success();
    }

    public String verifyCode(String username, String email, String value) {
        String key = codeKey(username, email);
        String cached = redisUtils.get(key);
        if (cached == null) {
            return "该验证码不存在或已失效";
        }
        if (!cached.equals(value)) {
            return "验证码不正确";
        }
        redisUtils.delete(key);
        return "true";
    }

    private static String codeKey(String username, String email) {
        return username + ":email:code:" + email;
    }
}
