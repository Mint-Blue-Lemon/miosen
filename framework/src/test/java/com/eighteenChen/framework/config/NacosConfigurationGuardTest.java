package com.eighteenChen.framework.config;

import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NacosConfigurationGuardTest {

    @Test
    void defaultStartupDoesNotRequireNacos() {
        try (var context = new GenericApplicationContext()) {
            context.setEnvironment(new MockEnvironment());
            assertThatCode(() -> new NacosConfigurationGuard().initialize(context)).doesNotThrowAnyException();
        }
    }

    @Test
    void missingOrMismatchedRemoteConfigurationStopsBeforeBeanCreation() {
        var environment = new MockEnvironment().withProperty("spring.application.name", "system");
        environment.setActiveProfiles("nacos");
        try (var context = new GenericApplicationContext()) {
            context.setEnvironment(environment);
            var guard = new NacosConfigurationGuard();
            assertThatThrownBy(() -> guard.initialize(context)).hasMessageContaining("Nacos 配置缺失");
            environment.setProperty("miosen.config.bundle-version", "1");
            environment.setProperty("miosen.config.service", "auth");
            assertThatThrownBy(() -> guard.initialize(context)).hasMessageContaining("服务不匹配");
            environment.setProperty("miosen.config.service", "system");
            assertThatCode(() -> guard.initialize(context)).doesNotThrowAnyException();
        }
    }
}
