package com.eighteenChen;

import com.eighteenChen.framework.mybatis.config.TenantProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;

import static org.assertj.core.api.Assertions.assertThat;

class GatewayTenantPropertiesContextTest {

    private final ReactiveWebApplicationContextRunner contextRunner = new ReactiveWebApplicationContextRunner()
            .withUserConfiguration(GatewayApplication.class)
            .withPropertyValues(
                    "spring.cloud.nacos.discovery.enabled=false",
                    "spring.nacos.config.enabled=false",
                    "miosen.tenant.enabled=true",
                    "miosen.tenant.column=tenant_scope_id",
                    "miosen.tenant.default-tenant-id=88"
            );

    @Test
    void gatewayRegistersAndBindsTenantProperties() {
        contextRunner.run(context -> {
            assertThat(context).hasSingleBean(TenantProperties.class);
            TenantProperties properties = context.getBean(TenantProperties.class);
            assertThat(properties.isEnabled()).isTrue();
            assertThat(properties.getColumn()).isEqualTo("tenant_scope_id");
            assertThat(properties.getDefaultTenantId()).isEqualTo(88L);
        });
    }
}
