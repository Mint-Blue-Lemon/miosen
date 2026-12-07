package com.eighteenChen.framework.common.redis;

import com.eighteenChen.framework.common.exception.ExternalServiceException;
import com.eighteenChen.framework.common.exception.RateLimitException;
import com.eighteenChen.framework.common.response.Constants;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.util.List;
import java.util.UUID;

@Component
public class VerificationCodeStore {

    private static final SecureRandom RANDOM = new SecureRandom();

    private static final DefaultRedisScript<Long> RESERVE_SEND = new DefaultRedisScript<>("""
            if redis.call('EXISTS', KEYS[1]) == 1 then return -1 end
            local count = tonumber(redis.call('GET', KEYS[2]) or '0')
            if count >= 10 then return -2 end
            redis.call('SET', KEYS[1], ARGV[1], 'EX', 60)
            if redis.call('INCR', KEYS[2]) == 1 then
                redis.call('EXPIRE', KEYS[2], 86400)
            end
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> STORE_CODE = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) ~= ARGV[1] then return 0 end
            redis.call('SET', KEYS[2], ARGV[2], 'EX', 300)
            redis.call('DEL', KEYS[3])
            return 1
            """, Long.class);

    private static final DefaultRedisScript<Long> VERIFY_CODE = new DefaultRedisScript<>("""
            local expected = redis.call('GET', KEYS[1])
            if not expected then return 0 end
            if expected == ARGV[1] then
                redis.call('DEL', KEYS[1], KEYS[2])
                return 1
            end
            local errors = redis.call('INCR', KEYS[2])
            if errors >= 5 then
                redis.call('DEL', KEYS[1], KEYS[2])
                return -2
            end
            redis.call('PEXPIRE', KEYS[2], redis.call('PTTL', KEYS[1]))
            return -1
            """, Long.class);

    private final RedisUtils redis;

    public VerificationCodeStore(RedisUtils redis) {
        this.redis = redis;
    }

    public void send(String recipientKey, String codeKey, String channel, CodeSender sender) {
        String reservation = UUID.randomUUID().toString();
        Long reserved = redis.executeScript(RESERVE_SEND, List.of(recipientKey + "cooldown", recipientKey + "daily"),
                reservation);
        if (Long.valueOf(-1L).equals(reserved)) {
            throw new RateLimitException(Constants.CODE_1000, "距离上次发送时间小于1分钟");
        }
        if (Long.valueOf(-2L).equals(reserved)) {
            throw new RateLimitException(Constants.CODE_1000, "该接收地址今日验证码发送次数已达上限");
        }
        if (!Long.valueOf(1L).equals(reserved)) {
            throw new ExternalServiceException(channel, "验证码暂不可用");
        }
        String code = String.valueOf(RANDOM.nextInt(900000) + 100000);
        if (!sender.send(code)) {
            throw new ExternalServiceException(channel, "验证码发送失败");
        }
        Long stored = redis.executeScript(STORE_CODE,
                List.of(recipientKey + "cooldown", codeKey + "value", codeKey + "attempts"), reservation, code);
        if (!Long.valueOf(1L).equals(stored)) {
            throw new ExternalServiceException(channel, "本次发送已超时，请重新获取验证码");
        }
    }

    public String verify(String codeKey, String code) {
        if (code == null || code.length() > 12 || !code.trim().matches("[0-9]{6}")) {
            return "验证码不正确";
        }
        Long verified = redis.executeScript(VERIFY_CODE, List.of(codeKey + "value", codeKey + "attempts"), code.trim());
        if (Long.valueOf(1L).equals(verified)) return "true";
        if (Long.valueOf(0L).equals(verified)) return "验证码已过期，请重新获取";
        if (Long.valueOf(-2L).equals(verified)) return "验证码错误次数过多，请重新获取";
        return "验证码不正确";
    }

    @FunctionalInterface
    public interface CodeSender {
        boolean send(String code);
    }
}
