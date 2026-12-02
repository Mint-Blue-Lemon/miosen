package com.eighteenChen.framework.web.config;

import com.eighteenChen.framework.web.service.ApiSyncService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnBean(ApiSyncService.class)
@ConditionalOnProperty(prefix = "miosen.sys-api.sync", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ApiSyncRunner implements ApplicationRunner {

    private final ApiSyncService apiSyncService;

    @Value("${miosen.deploy.integrated:false}")
    private boolean integrated;

    @Override
    public void run(ApplicationArguments args) {
        try {
            int count = apiSyncService.syncApis();
            log.info("API接口同步完成，共同步 {} 个接口", count);
            apiSyncService.refreshApiPolicyCache();
            log.info("接口访问策略缓存刷新完成");
        } catch (Exception e) {
            log.error("API接口同步失败", e);
            if (integrated) {
                throw e;
            }
        }
    }
}
