package com.eighteenChen.framework.common.util.spring;

import com.eighteenChen.framework.common.redis.RedisUtils;
import lombok.extern.slf4j.Slf4j;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;

/**
 * 系统配置工具类
 * 从Redis缓存中读取sys_config配置值
 */
@Slf4j
public class ConfigUtils {

    private static final String CONFIG_KEY_PREFIX = "SYS_CONFIG:";

    private static RedisUtils staticRedisUtils;

    @Resource
    private RedisUtils redisUtils;

    @PostConstruct
    public void init() {
        staticRedisUtils = redisUtils;
    }

    /**
     * 获取配置值（字符串）
     */
    public static String getValue(String key) {
        if (staticRedisUtils == null) {
            log.warn("RedisUtils未初始化");
            return null;
        }
        return staticRedisUtils.get(CONFIG_KEY_PREFIX + key);
    }

    /**
     * 获取配置值（整数）
     */
    public static Integer getInt(String key) {
        String value = getValue(key);
        if (value == null) {
            return null;
        }
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            log.warn("配置项 {} 不是有效整数: {}", key, value);
            return null;
        }
    }

    /**
     * 获取配置值（长整数）
     */
    public static Long getLong(String key) {
        String value = getValue(key);
        if (value == null) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            log.warn("配置项 {} 不是有效长整数: {}", key, value);
            return null;
        }
    }

    /**
     * 获取配置值（布尔）
     */
    public static Boolean getBoolean(String key) {
        String value = getValue(key);
        if (value == null) {
            return null;
        }
        return "true".equalsIgnoreCase(value) || "1".equals(value);
    }

    /**
     * 设置配置值
     */
    public static void setValue(String key, String value) {
        if (staticRedisUtils == null) {
            log.warn("RedisUtils未初始化");
            return;
        }
        staticRedisUtils.set(CONFIG_KEY_PREFIX + key, value);
    }

    /**
     * 删除配置缓存
     */
    public static void remove(String key) {
        if (staticRedisUtils == null) {
            log.warn("RedisUtils未初始化");
            return;
        }
        staticRedisUtils.delete(CONFIG_KEY_PREFIX + key);
    }
}
