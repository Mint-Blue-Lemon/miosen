package com.eighteenChen.framework.web.aspect;

import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.web.event.OperationLogEvent;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ConfigurableApplicationContext;

import java.lang.reflect.Method;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OperationLogAspectLifecycleTest {

    @Test
    void skipsOperationLogEventWhenApplicationIsClosing() throws Exception {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        ConfigurableApplicationContext context = mock(ConfigurableApplicationContext.class);
        when(context.isActive()).thenReturn(false);

        OperationLogAspect aspect = new OperationLogAspect(publisher, context);
        JoinPoint joinPoint = joinPointForLoggedMethod();

        aspect.doAfterReturning(joinPoint, loggedMethod().getAnnotation(OperationLog.class), null);

        verify(publisher, never()).publishEvent(any(OperationLogEvent.class));
    }

    @Test
    void publishesOperationLogEventWhileApplicationIsActive() throws Exception {
        ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
        ConfigurableApplicationContext context = mock(ConfigurableApplicationContext.class);
        when(context.isActive()).thenReturn(true);

        OperationLogAspect aspect = new OperationLogAspect(publisher, context);
        JoinPoint joinPoint = joinPointForLoggedMethod();

        aspect.doAfterReturning(joinPoint, loggedMethod().getAnnotation(OperationLog.class), null);

        verify(publisher).publishEvent(any(OperationLogEvent.class));
    }

    private static JoinPoint joinPointForLoggedMethod() throws Exception {
        MethodSignature signature = mock(MethodSignature.class);
        when(signature.getMethod()).thenReturn(loggedMethod());
        JoinPoint joinPoint = mock(JoinPoint.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(joinPoint.getArgs()).thenReturn(new Object[0]);
        return joinPoint;
    }

    private static Method loggedMethod() throws NoSuchMethodException {
        return TestController.class.getDeclaredMethod("logged");
    }

    private static final class TestController {
        @OperationLog(title = "test", saveParam = false, saveResult = false)
        private void logged() {
        }
    }
}
