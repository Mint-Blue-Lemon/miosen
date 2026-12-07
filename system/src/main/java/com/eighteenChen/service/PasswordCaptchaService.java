package com.eighteenChen.service;

import cn.hutool.captcha.LineCaptcha;
import cn.hutool.core.img.ImgUtil;
import com.eighteenChen.framework.common.exception.RateLimitException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.response.Constants;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class PasswordCaptchaService {

    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final SecureRandom RANDOM = new SecureRandom();
    private final RedisUtils redis;
    private final boolean enabled;

    public PasswordCaptchaService(RedisUtils redis,
                                  @Value("${miosen.auth.password-captcha-enabled:false}") boolean enabled) {
        this.redis = redis;
        this.enabled = enabled;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Challenge issue(Purpose purpose, String ip) {
        if (!enabled) {
            throw new ValidationException(Constants.CODE_700, "图形验证码未启用");
        }
        Long count = redis.reserveBelowLimit("password-captcha:issue:" + ip, 0, 1, 30, 1, TimeUnit.MINUTES);
        if (count == null || count < 0) {
            throw new RateLimitException(Constants.CODE_1000, "验证码获取过于频繁，请稍后重试");
        }
        StringBuilder answer = new StringBuilder(5);
        for (int i = 0; i < 5; i++) {
            answer.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        String id = UUID.randomUUID().toString().replace("-", "");
        LineCaptcha captcha = new LineCaptcha(136, 40, 5, 12);
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImgUtil.write(captcha.createImage(answer.toString()), "png", bytes);
        String data = Base64.getEncoder().encodeToString(bytes.toByteArray());
        redis.setEx(key(purpose, id), answer.toString(), 5, TimeUnit.MINUTES);
        return new Challenge(id, "data:image/png;base64," + data);
    }

    public void verify(Purpose purpose, String id, String code) {
        if (!enabled) {
            return;
        }
        String expected = id != null && id.matches("[0-9a-f]{32}")
                ? redis.getAndDelete(key(purpose, id)) : null;
        if (expected == null || code == null || code.length() > 12
                || !expected.equals(code.trim().toUpperCase(Locale.ROOT))) {
            throw new ValidationException(Constants.CODE_700, "图形验证码错误或已过期，请重新输入");
        }
    }

    private String key(Purpose purpose, String id) {
        return "password-captcha:" + purpose.name() + ":" + id;
    }

    public enum Purpose { LOGIN, REGISTER }

    public record Challenge(String id, String image) {
    }
}
