package com.eighteenChen.Config;

import com.eighteenChen.framework.common.util.thread.ThreadPoolUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

@Configuration
public class ExportTaskExecutorConfig {

    @Bean(name = "exportTaskExecutor", destroyMethod = "shutdown")
    public ThreadPoolExecutor exportTaskExecutor(
            @Value("${sys.export.workers:2}") int workers,
            @Value("${sys.export.queue-capacity:128}") int queueCapacity) {
        return new ThreadPoolExecutor(
                Math.max(1, workers), Math.max(1, workers), 0L, TimeUnit.SECONDS,
                new ArrayBlockingQueue<>(Math.max(1, queueCapacity)),
                new ThreadPoolUtils.NamedThreadFactory("export-"),
                new ThreadPoolExecutor.AbortPolicy());
    }
}
