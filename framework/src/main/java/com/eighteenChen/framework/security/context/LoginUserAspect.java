package com.eighteenChen.framework.security.context;
//
//import org.aspectj.lang.annotation.Before;
//import org.springframework.web.context.request.RequestContextHolder;
//import org.springframework.web.context.request.ServletRequestAttributes;
//import com.eighteenChen.LoginUser;
//
//import jakarta.servlet.http.HttpServletRequest;
//
//public class LoginUserAspect {
//    private static final ThreadLocal<LoginUser> loginUser = new ThreadLocal<>();
//
//    @Before("commonAspect.commonPointcut()")
//    public void captureLoginUserInfo() {
//        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
//        HttpServletRequest request = attributes.getRequest();
//
//
//    }
//}
