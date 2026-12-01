package com.eighteenChen.framework.common.config;

import com.eighteenChen.framework.common.util.spring.TenantContextTaskDecorator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Spring {@code @Async} 使用的默认异步执行器。
 */
@Configuration
public class TenantAsyncConfig {

    @Bean("taskExecutor")
    public ThreadPoolTaskExecutor tenantAwareTaskExecutor(
            TenantContextTaskDecorator tenantContextTaskDecorator) {
        int processors = Runtime.getRuntime().availableProcessors();
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(Math.max(2, processors));
        executor.setMaxPoolSize(Math.max(4, processors * 2));
        executor.setQueueCapacity(256);
        executor.setThreadNamePrefix("miosen-async-");
        executor.setTaskDecorator(tenantContextTaskDecorator);
        executor.setAcceptTasksAfterContextClose(false);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(30);
        executor.initialize();
        return executor;
    }
}
