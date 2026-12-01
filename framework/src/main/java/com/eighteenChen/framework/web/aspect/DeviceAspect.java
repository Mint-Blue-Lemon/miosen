package com.eighteenChen.framework.web.aspect;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.annotation.After;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import com.eighteenChen.framework.common.util.web.UserAgentUtils;

@Aspect
@Component
@Order(0)
@Slf4j
public class DeviceAspect {

    private static final ThreadLocal<String> deviceHolder = new ThreadLocal<>();

    @Before("com.eighteenChen.framework.web.aspect.commonAspect.commonPointcut()")
    public void captureDeviceInfo() {
        if (deviceHolder.get()!=null) {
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
            String deviceName = null;
            try {
                deviceName = UserAgentUtils.getUserOperatingSystem(attributes.getRequest());
            } catch (NullPointerException e) {
                deviceHolder.set("无法获取");
                return;
            }
            deviceHolder.set(deviceName);
        }
    }

    @After("com.eighteenChen.framework.web.aspect.commonAspect.commonPointcut()")
    public void cleanup() {
        deviceHolder.remove();
    }

    public static String getDevice() {
        return deviceHolder.get();
    }
}
