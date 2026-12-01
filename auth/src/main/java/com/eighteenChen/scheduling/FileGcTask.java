package com.eighteenChen.scheduling;

import com.eighteenChen.framework.web.service.FileReferenceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;

/**
 * 文件垃圾回收定时任务
 * 每天凌晨3点清理无引用的文件
 */
@Slf4j
@Component
@EnableScheduling
public class FileGcTask {

    @Resource
    private FileReferenceService fileReferenceService;

    @Scheduled(cron = "0 0 3 * * ?")
    public void run() {
        try {
            int count = fileReferenceService.cleanupOrphanFiles();
            if (count > 0) {
                log.info("文件GC任务执行完成，清理 {} 个文件", count);
            }
        } catch (Exception e) {
            log.error("文件GC任务执行异常", e);
        }
    }
}
