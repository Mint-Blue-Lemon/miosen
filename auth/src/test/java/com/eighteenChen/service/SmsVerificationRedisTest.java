package com.eighteenChen.service;

import com.eighteenChen.config.AuthSmsProperties;
import com.eighteenChen.framework.common.exception.RateLimitException;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.redis.VerificationCodeStore;
import com.eighteenChen.framework.common.response.AliyunCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;

@EnabledIfEnvironmentVariable(named = "MIOSEN_TEST_REDIS_PORT", matches = "[0-9]+")
class SmsVerificationRedisTest {

    private static final String PHONE = "13800138000";
    private final String prefix = "test:sms:" + UUID.randomUUID() + ":";
    private LettuceConnectionFactory connection;
    private StringRedisTemplate template;
    private SmsVerificationService service;

    @BeforeEach
    void setUp() {
        connection = new LettuceConnectionFactory("127.0.0.1", Integer.parseInt(System.getenv("MIOSEN_TEST_REDIS_PORT")));
        connection.afterPropertiesSet();
        template = new StringRedisTemplate(connection);
        RedisUtils redis = new RedisUtils(template);
        redis.setPrefix(prefix);
        service = new SmsVerificationService(new VerificationCodeStore(redis), new AuthSmsProperties());
    }

    @AfterEach
    void close() {
        if (template != null) {
            for (String suffix : new String[]{"cooldown", "daily", "value", "attempts"}) {
                template.delete(key(suffix));
            }
        }
        if (connection != null) connection.destroy();
    }

    @Test
    void concurrentVerificationCanSucceedOnlyOnce() throws Exception {
        String code = sendWithFakeProvider();
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> {
                start.await();
                return service.verifyCode(PHONE, code);
            });
            var second = executor.submit(() -> {
                start.await();
                return service.verifyCode(PHONE, code);
            });
            start.countDown();
            assertThat(new String[]{first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS)})
                    .containsExactlyInAnyOrder("true", "验证码已过期，请重新获取");
        }
    }

    @Test
    void resendCooldownPersistsAfterConsumptionAndDailyQuotaStopsNewSends() {
        String code = sendWithFakeProvider();
        assertThat(service.verifyCode(PHONE, code)).isEqualTo("true");
        assertThatThrownBy(() -> service.sendCode(PHONE)).isInstanceOf(RateLimitException.class);
        template.delete(key("cooldown"));
        template.opsForValue().set(key("daily"), "10", 1, TimeUnit.DAYS);
        assertThatThrownBy(() -> service.sendCode(PHONE)).isInstanceOf(RateLimitException.class)
                .hasMessageContaining("上限");
    }

    @Test
    void fifthFailureInvalidatesEvenTheCorrectCode() {
        String code = sendWithFakeProvider();
        String wrong = code.equals("000000") ? "000001" : "000000";
        for (int i = 0; i < 4; i++) {
            assertThat(service.verifyCode(PHONE, wrong)).isEqualTo("验证码不正确");
        }
        assertThat(service.verifyCode(PHONE, wrong)).contains("过多");
        assertThat(service.verifyCode(PHONE, code)).contains("已过期");
    }

    private String sendWithFakeProvider() {
        AtomicReference<String> code = new AtomicReference<>();
        try (var aliyun = mockStatic(AliyunCode.class)) {
            aliyun.when(() -> AliyunCode.sending(any())).thenAnswer(invocation -> {
                com.eighteenChen.Information message = invocation.getArgument(0);
                assertThat(message.getPhoneNumbers()).isEqualTo(PHONE);
                code.set(message.getParam());
                return true;
            });
            service.sendCode(PHONE);
        }
        return code.get();
    }

    private String key(String suffix) {
        return prefix + "code:sms:device-login:{" + PHONE + "}:" + suffix;
    }
}
