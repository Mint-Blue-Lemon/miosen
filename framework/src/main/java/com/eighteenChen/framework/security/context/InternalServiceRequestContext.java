package com.eighteenChen.framework.security.context;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * 当前请求的可信服务间调用标记。
 */
public final class InternalServiceRequestContext {

    public static final String TRUSTED_ATTRIBUTE =
            InternalServiceRequestContext.class.getName() + ".trusted";
    public static final String SOURCE_SERVICE_ATTRIBUTE =
            InternalServiceRequestContext.class.getName() + ".sourceService";

    private InternalServiceRequestContext() {
    }

    public static void markTrusted(HttpServletRequest request, String sourceService) {
        request.setAttribute(TRUSTED_ATTRIBUTE, Boolean.TRUE);
        request.setAttribute(SOURCE_SERVICE_ATTRIBUTE, sourceService);
    }

    public static boolean isTrusted() {
        HttpServletRequest request = currentRequest();
        return request != null && Boolean.TRUE.equals(request.getAttribute(TRUSTED_ATTRIBUTE));
    }

    public static String getSourceService() {
        HttpServletRequest request = currentRequest();
        if (request == null) {
            return null;
        }
        Object sourceService = request.getAttribute(SOURCE_SERVICE_ATTRIBUTE);
        return sourceService == null ? null : sourceService.toString();
    }

    private static HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }
}
