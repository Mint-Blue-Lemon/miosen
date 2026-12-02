package com.eighteenChen.framework.config;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/** 配置缺失时停止启动，防止误连本地默认库或以错误租户模式运行。 */
public class NacosConfigurationGuard implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    @Override
    public void initialize(ConfigurableApplicationContext context) {
        Environment environment = context.getEnvironment();
        if (!environment.acceptsProfiles(Profiles.of("nacos"))) {
            return;
        }
        String service = environment.getRequiredProperty("spring.application.name");
        if (!"1".equals(environment.getProperty("miosen.config.bundle-version"))
                || !service.equals(environment.getProperty("miosen.config.service"))) {
            throw new IllegalStateException("Nacos 配置缺失或服务不匹配；请导入 miosen-core-common.yml 与 "
                    + "miosen-core-" + service + ".yml，核对命名空间 ID 和分组，并运行 scripts/nacos_config.py check。");
        }
    }
}
