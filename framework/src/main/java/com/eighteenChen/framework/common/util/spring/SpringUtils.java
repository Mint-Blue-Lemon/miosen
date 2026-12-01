package com.eighteenChen.framework.common.util.spring;

import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Spring 上下文工具类
 * 可在任意位置获取 Bean、ApplicationContext、Environment
 */
@Component
public final class SpringUtils implements BeanFactoryPostProcessor, ApplicationContextAware, EnvironmentAware {

    private static ConfigurableListableBeanFactory beanFactory;
    private static ApplicationContext applicationContext;
    private static Environment environment;

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        SpringUtils.beanFactory = beanFactory;
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        SpringUtils.applicationContext = applicationContext;
    }

    @Override
    public void setEnvironment(Environment environment) {
        SpringUtils.environment = environment;
    }

    /** 获取 ApplicationContext */
    public static ApplicationContext getApplicationContext() {
        return applicationContext;
    }

    /** 获取 BeanFactory */
    public static ConfigurableListableBeanFactory getBeanFactory() {
        return beanFactory;
    }

    /** 获取 Environment */
    public static Environment getEnvironment() {
        return environment;
    }

    /** 根据类型获取 Bean */
    public static <T> T getBean(Class<T> clazz) {
        return beanFactory.getBean(clazz);
    }

    /** 根据名称获取 Bean */
    @SuppressWarnings("unchecked")
    public static <T> T getBean(String name) {
        return (T) beanFactory.getBean(name);
    }

    /** 根据名称和类型获取 Bean */
    public static <T> T getBean(String name, Class<T> clazz) {
        return beanFactory.getBean(name, clazz);
    }

    /** 判断是否包含某个 Bean */
    public static boolean containsBean(String name) {
        return beanFactory.containsBean(name);
    }

    /** 获取配置属性值 */
    public static String getProperty(String key) {
        return environment.getProperty(key);
    }

    /** 获取配置属性值（带默认值） */
    public static String getProperty(String key, String defaultValue) {
        return environment.getProperty(key, defaultValue);
    }

    /** 获取配置属性值（转为 int） */
    public static int getIntProperty(String key, int defaultValue) {
        String value = environment.getProperty(key);
        if (value == null) return defaultValue;
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** 获取配置属性值（转为 boolean） */
    public static boolean getBoolProperty(String key, boolean defaultValue) {
        String value = environment.getProperty(key);
        if (value == null) return defaultValue;
        return Boolean.parseBoolean(value);
    }

    /** 判断当前是否是开发环境 */
    public static boolean isDev() {
        String[] activeProfiles = environment.getActiveProfiles();
        for (String profile : activeProfiles) {
            if ("dev".equalsIgnoreCase(profile) || "development".equalsIgnoreCase(profile)) {
                return true;
            }
        }
        return false;
    }

    /** 判断当前是否是生产环境 */
    public static boolean isProd() {
        String[] activeProfiles = environment.getActiveProfiles();
        for (String profile : activeProfiles) {
            if ("prod".equalsIgnoreCase(profile) || "production".equalsIgnoreCase(profile)) {
                return true;
            }
        }
        return false;
    }

    /** 发布事件 */
    public static void publishEvent(Object event) {
        if (applicationContext == null) return;
        if (applicationContext instanceof ConfigurableApplicationContext configurable
                && !configurable.isActive()) return;
        applicationContext.publishEvent(event);
    }
}
