package com.eighteenChen.framework.common.util.web;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.io.IOException;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * Servlet 工具类
 */
public class ServletUtils {

    /** 获取当前请求 */
    public static HttpServletRequest getRequest() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttrs) {
            return servletAttrs.getRequest();
        }
        return null;
    }

    /** 获取当前响应 */
    public static HttpServletResponse getResponse() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        if (attributes instanceof ServletRequestAttributes servletAttrs) {
            return servletAttrs.getResponse();
        }
        return null;
    }

    /** 获取请求头 */
    public static String getHeader(String name) {
        HttpServletRequest request = getRequest();
        return request != null ? request.getHeader(name) : null;
    }

    /** 获取请求参数 */
    public static String getParameter(String name) {
        HttpServletRequest request = getRequest();
        return request != null ? request.getParameter(name) : null;
    }

    /** 获取请求 URL（不含查询参数） */
    public static String getRequestURI() {
        HttpServletRequest request = getRequest();
        return request != null ? request.getRequestURI() : null;
    }

    /** 获取完整请求 URL（含查询参数） */
    public static String getRequestURL() {
        HttpServletRequest request = getRequest();
        return request != null ? request.getRequestURL().toString() : null;
    }

    /** 获取请求方法（GET/POST/...） */
    public static String getMethod() {
        HttpServletRequest request = getRequest();
        return request != null ? request.getMethod() : null;
    }

    /** 获取客户端真实 IP */
    public static String getClientIp() {
        HttpServletRequest request = getRequest();
        return IpUtil.getIpAddr(request);
    }

    /** 获取 User-Agent */
    public static String getUserAgent() {
        HttpServletRequest request = getRequest();
        return request != null ? request.getHeader("User-Agent") : null;
    }

    /** 获取 Referer */
    public static String getReferer() {
        HttpServletRequest request = getRequest();
        return request != null ? request.getHeader("Referer") : null;
    }

    /** 判断是否是 AJAX 请求 */
    public static boolean isAjax(HttpServletRequest request) {
        String header = request.getHeader("X-Requested-With");
        return "XMLHttpRequest".equalsIgnoreCase(header);
    }

    /** 判断是否是 AJAX 请求（自动获取当前请求） */
    public static boolean isAjax() {
        HttpServletRequest request = getRequest();
        return request != null && isAjax(request);
    }

    /** 获取 Cookie 值 */
    public static String getCookie(String name) {
        HttpServletRequest request = getRequest();
        if (request == null || request.getCookies() == null) return null;
        for (Cookie cookie : request.getCookies()) {
            if (name.equals(cookie.getName())) {
                return URLDecoder.decode(cookie.getValue(), StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    /** 设置 Cookie */
    public static void setCookie(String name, String value, int maxAge, String path) {
        HttpServletResponse response = getResponse();
        if (response == null) return;
        Cookie cookie = new Cookie(name, URLEncoder.encode(value, StandardCharsets.UTF_8));
        cookie.setPath(path != null ? path : "/");
        cookie.setHttpOnly(true);
        cookie.setMaxAge(maxAge);
        response.addCookie(cookie);
    }

    /** 删除 Cookie */
    public static void removeCookie(String name) {
        setCookie(name, "", 0, "/");
    }

    /** 返回 JSON 响应 */
    public static void renderJson(HttpServletResponse response, int status, String json) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write(json);
    }

    /** 返回成功 JSON 响应 */
    public static void renderSuccess(HttpServletResponse response, String json) throws IOException {
        renderJson(response, 200, json);
    }

    /** 返回错误 JSON 响应 */
    public static void renderError(HttpServletResponse response, int status, String message) throws IOException {
        renderJson(response, status, "{\"code\":" + status + ",\"msg\":\"" + message + "\"}");
    }
}
