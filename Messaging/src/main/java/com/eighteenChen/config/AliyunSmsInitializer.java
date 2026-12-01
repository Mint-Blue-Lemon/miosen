package com.eighteenChen.config;

import com.eighteenChen.framework.common.response.AliyunCode;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class AliyunSmsInitializer {

    private final AliyunSmsProperties properties;

    public AliyunSmsInitializer(AliyunSmsProperties properties) {
        this.properties = properties;
    }

    @PostConstruct
    public void initialize() {
        if (!properties.hasCredentials()) {
            log.warn("Aliyun SMS is disabled because credentials are not configured");
            return;
        }
        AliyunCode.init(properties.getRegionId(), properties.getAccessKeyId(), properties.getAccessKeySecret());
    }
}
