package com.eighteenChen.standalone;

import com.eighteenChen.AuthApplication;
import com.eighteenChen.MessagingApplication;
import com.eighteenChen.SystemApplication;
import com.eighteenChen.framework.feign.config.FeignConfiguration;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.AutoConfigurationExcludeFilter;
import org.springframework.boot.context.TypeExcludeFilter;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import java.util.Map;

@SpringBootApplication
@ComponentScan(basePackages = "com.eighteenChen", excludeFilters = {
        @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {
                AuthApplication.class, SystemApplication.class, MessagingApplication.class, FeignConfiguration.class
        }),
        @ComponentScan.Filter(type = FilterType.CUSTOM, classes = {
                TypeExcludeFilter.class, AutoConfigurationExcludeFilter.class
        })
})
@EnableAsync
@EnableScheduling
@EnableTransactionManagement
public class StandaloneApplication {

    public static void main(String[] args) {
        SpringApplication app = new SpringApplication(StandaloneApplication.class);
        app.setDefaultProperties(Map.of("spring.config.name", "core-standalone"));
        app.run(args);
    }
}
