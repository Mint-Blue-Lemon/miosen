package com.eighteenChen.framework.web.device;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.servlet.HandlerInterceptor;

public class DeviceResolverHandlerInterceptor implements HandlerInterceptor {

    private static final String DEVICE_REQUEST_ATTRIBUTE = "currentDevice";

    private static final String[] MOBILE_KEYWORDS = {
        "mobile", "android", "iphone", "ipod", "opera mini", "iemobile", "wpdesktop"
    };
    private static final String[] TABLET_KEYWORDS = {
        "ipad", "tablet", "kindle", "silk", "playbook"
    };

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Device device = resolveDevice(request);
        request.setAttribute(DEVICE_REQUEST_ATTRIBUTE, device);
        return true;
    }

    public static Device resolveDevice(HttpServletRequest request) {
        String userAgent = request.getHeader("User-Agent");
        if (userAgent == null) {
            return new SimpleDevice(false, false);
        }
        String ua = userAgent.toLowerCase();
        boolean tablet = containsAny(ua, TABLET_KEYWORDS);
        boolean mobile = !tablet && containsAny(ua, MOBILE_KEYWORDS);
        return new SimpleDevice(mobile, tablet);
    }

    private static boolean containsAny(String ua, String[] keywords) {
        for (String keyword : keywords) {
            if (ua.contains(keyword)) {
                return true;
            }
        }
        return false;
    }
}
