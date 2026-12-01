package com.eighteenChen.framework.web.aspect;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.annotation.After;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import com.eighteenChen.framework.common.util.web.IpUtil;

@Aspect
@Component
@Order(0)
@Slf4j
public class IpAspect {

    private static final ThreadLocal<String> requestIp = new ThreadLocal<>();

    @Before("com.eighteenChen.framework.web.aspect.commonAspect.commonPointcut()")
    public void captureDeviceInfo() {
        //判断是否存在在应用上下文中
        if (requestIp.get()!=null) {
            return;
        }
        ServletRequestAttributes attributes = null;
        try {
            attributes = (ServletRequestAttributes) RequestContextHolder
                    .getRequestAttributes();
        } catch (NullPointerException e) {
            log.warn("无法获取请求头信息!");
        }
        if (attributes != null) {
            String ip = IpUtil.getIpAddr(attributes.getRequest());
            requestIp.set(ip);
        }
    }

    @After("com.eighteenChen.framework.web.aspect.commonAspect.commonPointcut()")
    public void cleanup() {
        requestIp.remove();
    }

    public static String getIp() {
        return requestIp.get();
    }
}
