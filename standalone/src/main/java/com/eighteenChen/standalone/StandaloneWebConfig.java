package com.eighteenChen.standalone;

import com.eighteenChen.AuthApplication;
import com.eighteenChen.MessagingApplication;
import com.eighteenChen.SystemApplication;
import com.eighteenChen.framework.web.config.CoreApiNamespace;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.util.ClassUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;
import java.net.URL;
import java.util.Objects;

@Configuration(proxyBeanMethods = false)
class StandaloneWebConfig implements WebMvcConfigurer {
    private static final String LEGACY_OSS_PREFIX = "/management/oss/";

    @Bean
    FilterRegistrationBean<OncePerRequestFilter> legacyOssRoute() {
        var registration = new FilterRegistrationBean<OncePerRequestFilter>(new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                            FilterChain chain) throws ServletException, IOException {
                String uri = request.getRequestURI();
                if (!uri.startsWith(LEGACY_OSS_PREFIX)) {
                    chain.doFilter(request, response);
                    return;
                }
                String path = "/common/oss/" + uri.substring(LEGACY_OSS_PREFIX.length());
                // Match the Gateway rewrite before both policy lookup and MVC handler mapping.
                chain.doFilter(new HttpServletRequestWrapper(request) {
                    @Override
                    public String getRequestURI() {
                        return path;
                    }

                    @Override
                    public String getServletPath() {
                        return path;
                    }
                }, response);
            }
        });
        registration.setName("legacyOssRoute");
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
        return registration;
    }

    @Override
    public void configurePathMatch(PathMatchConfigurer configurer) {
        addModulePrefix(configurer, CoreApiNamespace.AUTH, AuthApplication.class);
        addModulePrefix(configurer, CoreApiNamespace.SYSTEM, SystemApplication.class);
        addModulePrefix(configurer, CoreApiNamespace.MESSAGING, MessagingApplication.class);
    }

    private static void addModulePrefix(PathMatchConfigurer configurer, CoreApiNamespace namespace,
                                        Class<?> moduleApplication) {
        // Controller packages are shared; the class origin is the module JAR or Maven classes directory.
        URL moduleLocation = Objects.requireNonNull(location(moduleApplication), "Missing module class origin");
        configurer.addPathPrefix(namespace.prefix(), type ->
                moduleLocation.equals(location(ClassUtils.getUserClass(type))));
    }

    private static URL location(Class<?> type) {
        var source = type.getProtectionDomain().getCodeSource();
        return source == null ? null : source.getLocation();
    }
}
