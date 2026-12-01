package com.eighteenChen.framework.web.aspect;

import com.alibaba.fastjson2.JSON;
import com.eighteenChen.LogEntity.OperLog;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.web.event.OperationLogEvent;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.util.Date;

/**
 * 操作日志切面
 * 拦截@OperationLog注解，通过事件机制异步记录操作日志
 */
@Aspect
@Component
@Slf4j
public class OperationLogAspect {

    private final ApplicationEventPublisher eventPublisher;
    private final ConfigurableApplicationContext applicationContext;

    public OperationLogAspect(ApplicationEventPublisher eventPublisher,
                              ConfigurableApplicationContext applicationContext) {
        this.eventPublisher = eventPublisher;
        this.applicationContext = applicationContext;
    }

    @AfterReturning(pointcut = "@annotation(operationLog)", returning = "result")
    public void doAfterReturning(JoinPoint joinPoint, OperationLog operationLog, Object result) {
        handleLog(joinPoint, operationLog, null, result);
    }

    @AfterThrowing(pointcut = "@annotation(operationLog)", throwing = "e")
    public void doAfterThrowing(JoinPoint joinPoint, OperationLog operationLog, Exception e) {
        handleLog(joinPoint, operationLog, e, null);
    }

    private void handleLog(JoinPoint joinPoint, OperationLog operationLog, Exception e, Object result) {
        try {
            OperLog operLog = new OperLog();
            operLog.setTitle(operationLog.title());

            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            operLog.setMethod(method.getDeclaringClass().getName() + "." + method.getName() + "()");

            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                operLog.setRequestMethod(request.getMethod());
                operLog.setOperUrl(request.getRequestURI());
                operLog.setOperIp(IpAspect.getIp());
            }

            operLog.setOperName(SecurityUtils.getUserName());
            operLog.setOperTime(new Date());

            if (operationLog.saveParam()) {
                try {
                    String params = JSON.toJSONString(joinPoint.getArgs());
                    operLog.setOperParam(params.length() > 2000 ? params.substring(0, 2000) : params);
                } catch (Exception ex) {
                    operLog.setOperParam("参数序列化失败");
                }
            }

            if (e != null) {
                operLog.setStatus(1);
                operLog.setErrorMsg(e.getMessage() != null && e.getMessage().length() > 500
                        ? e.getMessage().substring(0, 500) : e.getMessage());
            } else {
                operLog.setStatus(0);
                if (operationLog.saveResult() && result != null) {
                    try {
                        String resultStr = JSON.toJSONString(result);
                        operLog.setJsonResult(resultStr.length() > 2000 ? resultStr.substring(0, 2000) : resultStr);
                    } catch (Exception ex) {
                        // 忽略结果序列化异常，不能影响主业务流程
                    }
                }
            }

            // 通过事件机制发布，由各服务模块监听并持久化，避免跨模块依赖
            if (applicationContext.isActive()) {
                eventPublisher.publishEvent(new OperationLogEvent(this, operLog));
            }
        } catch (Exception ex) {
            log.error("记录操作日志异常: {}", ex.getMessage(), ex);
        }
    }
}
