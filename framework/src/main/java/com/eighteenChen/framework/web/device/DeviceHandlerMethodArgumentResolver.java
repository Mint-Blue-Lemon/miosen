package com.eighteenChen.framework.web.device;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

public class DeviceHandlerMethodArgumentResolver implements HandlerMethodArgumentResolver {

    private static final String DEVICE_REQUEST_ATTRIBUTE = "currentDevice";

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return Device.class.isAssignableFrom(parameter.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
        if (request == null) {
            return new SimpleDevice(false, false);
        }
        Device device = (Device) request.getAttribute(DEVICE_REQUEST_ATTRIBUTE);
        if (device == null) {
            device = DeviceResolverHandlerInterceptor.resolveDevice(request);
        }
        return device;
    }
}
