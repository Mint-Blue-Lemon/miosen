package com.eighteenChen.framework.common.util;

import java.util.*;
import java.util.function.Function;

/**
 * 枚举工具类
 */
public class EnumUtils {

    /**
     * 根据字段值查找枚举
     *
     * @param enumClass  枚举类
     * @param extractor  字段提取函数
     * @param value      要匹配的值
     * @param <E>        枚举类型
     * @param <V>        字段类型
     * @return 匹配的枚举值，未找到返回 null
     */
    public static <E extends Enum<E>, V> E findByValue(Class<E> enumClass, Function<E, V> extractor, V value) {
        if (enumClass == null || extractor == null || value == null) return null;
        for (E e : enumClass.getEnumConstants()) {
            if (value.equals(extractor.apply(e))) {
                return e;
            }
        }
        return null;
    }

    /**
     * 根据枚举名称查找（忽略大小写）
     */
    public static <E extends Enum<E>> E findByName(Class<E> enumClass, String name) {
        if (enumClass == null || name == null) return null;
        for (E e : enumClass.getEnumConstants()) {
            if (name.equalsIgnoreCase(e.name())) {
                return e;
            }
        }
        return null;
    }

    /**
     * 获取枚举的所有名称列表
     */
    public static <E extends Enum<E>> List<String> getNames(Class<E> enumClass) {
        if (enumClass == null) return new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (E e : enumClass.getEnumConstants()) {
            names.add(e.name());
        }
        return names;
    }

    /**
     * 判断枚举中是否包含指定名称
     */
    public static <E extends Enum<E>> boolean contains(Class<E> enumClass, String name) {
        return findByName(enumClass, name) != null;
    }

    /**
     * 枚举转 Map（name -> label）
     * 要求枚举有 getLabel() 或 getCode() 方法
     */
    public static <E extends Enum<E>> Map<String, String> toMap(Class<E> enumClass, Function<E, String> labelExtractor) {
        Map<String, String> map = new LinkedHashMap<>();
        if (enumClass == null) return map;
        for (E e : enumClass.getEnumConstants()) {
            map.put(e.name(), labelExtractor.apply(e));
        }
        return map;
    }

    /**
     * 安全转枚举（异常返回 null）
     */
    public static <E extends Enum<E>> E safeValueOf(Class<E> enumClass, String name) {
        try {
            return Enum.valueOf(enumClass, name);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 安全转枚举（异常返回默认值）
     */
    public static <E extends Enum<E>> E safeValueOf(Class<E> enumClass, String name, E defaultValue) {
        E result = safeValueOf(enumClass, name);
        return result != null ? result : defaultValue;
    }
}
