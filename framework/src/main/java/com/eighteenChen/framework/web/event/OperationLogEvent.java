package com.eighteenChen.framework.web.event;

import com.eighteenChen.LogEntity.OperLog;
import lombok.Getter;
import org.springframework.context.ApplicationEvent;

/**
 * 操作日志事件
 * 由 OperationLogAspect 发布，由各服务模块监听并持久化
 */
@Getter
public class OperationLogEvent extends ApplicationEvent {

    private final OperLog operLog;

    public OperationLogEvent(Object source, OperLog operLog) {
        super(source);
        this.operLog = operLog;
    }
}
