package com.eighteenChen;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import lombok.extern.slf4j.Slf4j;

@SpringBootApplication
@EnableAsync
@EnableTransactionManagement
@EnableFeignClients("com.eighteenChen.framework.feign.client")
@Slf4j
public class SystemApplication {
    public static void main(String[] args) {
        SpringApplication.run(SystemApplication.class,args);
        log.info("系统管理服务启动成功");
    }
}
