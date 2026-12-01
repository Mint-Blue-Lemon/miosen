package com.eighteenChen.controller;

import lombok.extern.slf4j.Slf4j;
import com.eighteenChen.Information;
import com.eighteenChen.config.AuthSmsProperties;
import com.eighteenChen.framework.common.exception.ExternalServiceException;
import com.eighteenChen.framework.common.exception.RateLimitException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.util.validate.ValidateUtils;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.response.AliyunCode;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import java.security.SecureRandom;
import java.util.concurrent.TimeUnit;

/**
 * 手机短信验证码的下发与校验，仅允许可信内部服务（system 等）调用。
 *
 * <p>下发和校验必须使用同一个 Redis key（{@link RedisKeys#codePhone(String)}），
 * 历史实现下发时写的是裸手机号 key、校验时读的是 {@code code:phone:<手机号>}，
 * 短信还会把 Redis key 前缀当手机号发给阿里云，导致验证码链路整条不可用。</p>
 */
@RestController
@RequestMapping("redis15")
@Slf4j
@RequiresInternalService
public class AliyunCodeController {

    /** 验证码有效期（分钟）。 */
    private static final int CODE_TTL_MINUTES = 5;
    /** 同一手机号两次下发的最小间隔（秒）。 */
    private static final long RESEND_INTERVAL_SECONDS = 60;
    /** 同一手机号 24 小时内最多下发次数。 */
    private static final int DAILY_SEND_LIMIT = 10;
    /** 单条验证码允许的最大连续错误次数。 */
    private static final int MAX_VERIFY_ATTEMPTS = 5;

    private static final SecureRandom RANDOM = new SecureRandom();

    @Resource
    private RedisUtils redisUtils;

    @Resource
    private AuthSmsProperties smsProperties;

    AliyunCodeController() {
        log.info("短信服务加载");
    }

    /**
     * 下发短信验证码。value 为纯手机号。
     */
    @PostMapping("generate")
    public Result SendingPhoneCode(String value) {
        String phone = value == null ? "" : value.trim();
        if (!ValidateUtils.isMobile(phone)) {
            throw new ValidationException(Constants.CODE_701, "手机号格式有误");
        }

        String codeKey = RedisKeys.codePhone(phone);
        long remainingSeconds = remainingSeconds(codeKey);
        if (remainingSeconds > TimeUnit.MINUTES.toSeconds(CODE_TTL_MINUTES) - RESEND_INTERVAL_SECONDS) {
            throw new RateLimitException(Constants.CODE_1000, "距离上次发送时间小于1分钟");
        }

        String dailyKey = RedisKeys.codePhoneDaily(phone);
        if (increase(dailyKey, TimeUnit.DAYS.toSeconds(1)) > DAILY_SEND_LIMIT) {
            throw new RateLimitException(Constants.CODE_1000, "该手机号今日验证码发送次数已达上限");
        }

        String verifyCode = String.valueOf(RANDOM.nextInt(900000) + 100000);
        Information information = new Information();
        // 必须是纯手机号；历史实现把 code:phone: 前缀一起传给阿里云，短信必然失败。
        information.setPhoneNumbers(phone);
        information.setParam(verifyCode);
        smsProperties.applyTo(information);

        if (!AliyunCode.sending(information)) {
            throw new ExternalServiceException("短信", "验证码发送失败");
        }

        redisUtils.setEx(codeKey, verifyCode, CODE_TTL_MINUTES, TimeUnit.MINUTES);
        redisUtils.delete(RedisKeys.codePhoneAttempts(phone));
        log.info("手机号 {} 验证码已下发，有效期 {} 分钟", maskPhone(phone), CODE_TTL_MINUTES);
        return Result.success();
    }

    /**
     * 校验验证码，成功返回字符串 "true"，失败返回中文原因。
     * 连续输错 {@value #MAX_VERIFY_ATTEMPTS} 次后作废当前验证码，防止暴力猜测。
     */
    @PostMapping("checking")
    public String GetPhoneCode(@RequestParam("key") String key, @RequestParam("value") String value) {
        String phone = key == null ? "" : key.trim();
        if (phone.isEmpty() || value == null || value.isBlank()) {
            return "验证码不正确";
        }
        String codeKey = RedisKeys.codePhone(phone);
        String cached = redisUtils.get(codeKey);
        if (cached == null) {
            return "验证码已过期，请重新获取";
        }
        if (!cached.equals(value.trim())) {
            String attemptsKey = RedisKeys.codePhoneAttempts(phone);
            if (increase(attemptsKey, TimeUnit.MINUTES.toSeconds(CODE_TTL_MINUTES)) >= MAX_VERIFY_ATTEMPTS) {
                redisUtils.delete(codeKey);
                redisUtils.delete(attemptsKey);
                log.warn("手机号 {} 验证码错误次数超限，已作废", maskPhone(phone));
                return "验证码错误次数过多，请重新获取";
            }
            return "验证码不正确";
        }
        redisUtils.delete(codeKey);
        redisUtils.delete(RedisKeys.codePhoneAttempts(phone));
        return "true";
    }

    private long remainingSeconds(String key) {
        Long expire = redisUtils.getExpire(key);
        return expire == null ? -1L : expire;
    }

    /** 自增计数，首次写入时设置过期时间；返回自增后的值。 */
    private long increase(String key, long ttlSeconds) {
        Long count = redisUtils.incrBy(key, 1L);
        if (count != null && count == 1L) {
            redisUtils.expire(key, ttlSeconds, TimeUnit.SECONDS);
        }
        return count == null ? 0L : count;
    }

    private String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "***";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }
}