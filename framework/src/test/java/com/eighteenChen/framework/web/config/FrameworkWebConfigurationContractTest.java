package com.eighteenChen.framework.web.config;

import com.eighteenChen.framework.web.service.ApiSyncService;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Test;
import org.redisson.config.Config;
import org.redisson.config.SingleServerConfig;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;

class FrameworkWebConfigurationContractTest {

    @Test
    void apiSyncShouldSelectApplicationRequestMapping() throws NoSuchFieldException {
        Field field = ApiSyncService.class.getDeclaredField("handlerMapping");
        Resource resource = field.getAnnotation(Resource.class);

        assertThat(resource).isNotNull();
        assertThat(resource.name()).isEqualTo("requestMappingHandlerMapping");
    }

    @Test
    void redissonShouldUseSpringDataRedisConnectionAndPassword() {
        RedissonConfig redissonConfig = new RedissonConfig();
        ReflectionTestUtils.setField(redissonConfig, "host", "redis.internal");
        ReflectionTestUtils.setField(redissonConfig, "port", 6380);
        ReflectionTestUtils.setField(redissonConfig, "database", 3);
        ReflectionTestUtils.setField(redissonConfig, "password", "test-password");

        Config config = redissonConfig.createConfig();
        SingleServerConfig server = config.useSingleServer();

        assertThat(server.getAddress()).isEqualTo("redis://redis.internal:6380");
        assertThat(server.getDatabase()).isEqualTo(3);
        assertThat(server.getPassword()).isEqualTo("test-password");
    }
}
