package com.eighteenChen.framework.web.aspect;

import com.eighteenChen.framework.security.context.SecurityUtils;
import org.aspectj.lang.annotation.After;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class commonAspect {
        @Pointcut("execution(* com.eighteenChen.controller..*(..))")
        public void commonPointcut() {}

        @After("commonPointcut()")
        public void cleanupThreadLocal() {
                SecurityUtils.clearUser();
        }
}
