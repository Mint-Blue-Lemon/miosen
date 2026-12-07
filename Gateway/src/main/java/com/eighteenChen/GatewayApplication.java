package com.eighteenChen;

import com.eighteenChen.framework.mybatis.config.TenantProperties;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.ComponentScan;

@Slf4j
@SpringBootApplication
@ComponentScan(basePackages = "com.eighteenChen.gateway")
@EnableConfigurationProperties({TenantProperties.class, com.eighteenChen.framework.security.api.ApiVersionProperties.class})
public class GatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
        log.info("Gateway网关服务启动成功");
    }
}
