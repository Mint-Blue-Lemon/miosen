package com.eighteenChen.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.eighteenChen.framework.web.interceptor.FileRefInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 将 FileRefInterceptor 注入到 MybatisPlusInterceptor 的拦截器链中
 */
@Slf4j
@Configuration
public class MybatisConfig {

    @Bean
    public BeanPostProcessor fileRefInterceptorInjector(FileRefInterceptor fileRefInterceptor) {
        return new BeanPostProcessor() {
            @Override
            public Object postProcessAfterInitialization(Object bean, String beanName) throws BeansException {
                if (bean instanceof MybatisPlusInterceptor mpi) {
                    mpi.addInnerInterceptor(fileRefInterceptor);
                    log.info("FileRefInterceptor 已注入 MybatisPlusInterceptor");
                }
                return bean;
            }
        };
    }
}
