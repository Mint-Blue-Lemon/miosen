package com.eighteenChen.framework.security.aspect;

import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.security.context.InternalServiceRequestContext;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Order(-10)
public class InternalServiceAccessAspect {

    @Before("@within(com.eighteenChen.framework.security.annotation.RequiresInternalService)"
            + " || @annotation(com.eighteenChen.framework.security.annotation.RequiresInternalService)")
    public void requireInternalService() {
        if (!InternalServiceRequestContext.isTrusted()) {
            throw new ForbiddenException("该接口仅允许可信内部服务调用");
        }
    }
}
