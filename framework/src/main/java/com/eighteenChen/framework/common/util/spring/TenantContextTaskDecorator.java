package com.eighteenChen.framework.common.util.spring;

import org.springframework.core.task.TaskDecorator;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 将提交线程中的租户上下文传递给异步工作线程。
 */
@Component
public class TenantContextTaskDecorator implements TaskDecorator {

    @Override
    public Runnable decorate(Runnable runnable) {
        TenantUtils.TenantContextSnapshot tenantSnapshot = TenantUtils.captureContext();
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return () -> {
            SecurityContext previousContext = SecurityContextHolder.getContext();
            SecurityContext taskContext = SecurityContextHolder.createEmptyContext();
            taskContext.setAuthentication(authentication);
            try {
                SecurityContextHolder.setContext(taskContext);
                TenantUtils.runWithContext(tenantSnapshot, runnable);
            } finally {
                SecurityContextHolder.clearContext();
                if (previousContext.getAuthentication() != null) {
                    SecurityContextHolder.setContext(previousContext);
                }
            }
        };
    }
}
