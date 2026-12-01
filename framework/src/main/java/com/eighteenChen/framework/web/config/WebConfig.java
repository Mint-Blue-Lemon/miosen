package com.eighteenChen.framework.web.config;

import com.eighteenChen.framework.security.interceptor.PlatformAccessInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.context.request.RequestContextListener;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Slf4j
@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final PlatformAccessInterceptor platformAccessInterceptor;

    WebConfig(PlatformAccessInterceptor platformAccessInterceptor) {
      log.info("web config init");
      this.platformAccessInterceptor = platformAccessInterceptor;
    }

    @Bean
    public RequestContextListener requestContextListener() {
        return new RequestContextListener();
    }

    /**
     * 平台级/内部接口守卫必须在参数解析之前执行，否则 @Valid 会先抛出 400，
     * 把字段约束细节暴露给无权访问的调用方。
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(platformAccessInterceptor).addPathPatterns("/**");
    }
}
