package com.eighteenChen.listener;

import com.eighteenChen.framework.web.event.OperationLogEvent;
import com.eighteenChen.mapper.OperLogMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 操作日志事件监听器
 * 监听 OperationLogEvent 并持久化到数据库
 */
@Component
@Slf4j
public class OperationLogEventListener {

    private final OperLogMapper operLogMapper;
    private final AtomicBoolean accepting = new AtomicBoolean(true);

    public OperationLogEventListener(OperLogMapper operLogMapper) {
        this.operLogMapper = operLogMapper;
    }

    @EventListener
    public void onContextClosed(ContextClosedEvent event) {
        accepting.set(false);
    }

    @Async("taskExecutor")
    @EventListener
    public void onOperationLogEvent(OperationLogEvent event) {
        if (!accepting.get()) {
            return;
        }
        try {
            operLogMapper.insert(event.getOperLog());
        } catch (Exception e) {
            log.error("保存操作日志失败: {}", e.getMessage(), e);
        }
    }
}
