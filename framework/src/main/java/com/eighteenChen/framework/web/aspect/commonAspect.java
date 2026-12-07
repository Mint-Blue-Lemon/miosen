package com.eighteenChen.framework.web.aspect;

import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class commonAspect {
        @Pointcut("execution(* com.eighteenChen.controller..*(..))")
        public void commonPointcut() {}

}
