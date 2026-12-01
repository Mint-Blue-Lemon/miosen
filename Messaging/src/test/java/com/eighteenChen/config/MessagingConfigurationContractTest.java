package com.eighteenChen.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class MessagingConfigurationContractTest {

    @Test
    void disablesDefaultMailHealthIndicatorForDynamicallyManagedChannels() throws IOException {
        var propertySources = new YamlPropertySourceLoader()
                .load("messaging-application", new ClassPathResource("application.yml"));

        assertThat(propertySources)
                .anySatisfy(source -> assertThat(source.getProperty("management.health.mail.enabled"))
                        .isEqualTo(false));
    }
}
