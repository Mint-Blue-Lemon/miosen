package com.eighteenChen.framework.common.util;

import cn.hutool.core.bean.BeanUtil;
import com.eighteenChen.framework.common.exception.BeanConvertException;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 严格模式 Bean 转换工具
 *
 * 目标：替代直接使用 BeanUtil.copyProperties，
 * 在字段类型不兼容时给出显性报错。
 */
public final class BeanConvert {

    private static final Set<String> DEFAULT_IGNORED_FIELDS = Set.of(
            "serialVersionUID", "params", "searchValue"
    );

    private static final Map<Class<?>, Map<String, Field>> FIELD_CACHE = new ConcurrentHashMap<>();

    private BeanConvert() {
    }

    public static <S, T> T to(Class<S> sourceClass, Class<T> targetClass, S source) {
        if (source == null) {
            return null;
        }
        validate(sourceClass, targetClass, Collections.emptySet());
        return BeanUtil.copyProperties(source, targetClass);
    }

    public static <T> T to(Object source, Class<T> targetClass) {
        if (source == null) {
            return null;
        }
        validate(source.getClass(), targetClass, Collections.emptySet());
        return BeanUtil.copyProperties(source, targetClass);
    }

    public static <S, T> T to(Class<S> sourceClass, Class<T> targetClass, S source, Set<String> ignoredFields) {
        if (source == null) {
            return null;
        }
        validate(sourceClass, targetClass, ignoredFields);
        return BeanUtil.copyProperties(source, targetClass);
    }

    public static <T> T to(Object source, Class<T> targetClass, Set<String> ignoredFields) {
        if (source == null) {
            return null;
        }
        validate(source.getClass(), targetClass, ignoredFields);
        return BeanUtil.copyProperties(source, targetClass);
    }

    public static <S, T> void copy(Class<S> sourceClass, Class<T> targetClass, S source, T target) {
        if (source == null || target == null) {
            return;
        }
        validate(sourceClass, targetClass, Collections.emptySet());
        BeanUtil.copyProperties(source, target);
    }

    public static <S, T> void copy(S source, T target) {
        if (source == null || target == null) {
            return;
        }
        validate(source.getClass(), target.getClass(), Collections.emptySet());
        BeanUtil.copyProperties(source, target);
    }

    public static <S, T> void copy(Class<S> sourceClass, Class<T> targetClass, S source, T target, Set<String> ignoredFields) {
        if (source == null || target == null) {
            return;
        }
        validate(sourceClass, targetClass, ignoredFields);
        BeanUtil.copyProperties(source, target);
    }

    public static <S, T> void copy(S source, T target, Set<String> ignoredFields) {
        if (source == null || target == null) {
            return;
        }
        validate(source.getClass(), target.getClass(), ignoredFields);
        BeanUtil.copyProperties(source, target);
    }

    public static <T> List<T> toList(Collection<?> sources, Class<T> targetClass) {
        if (sources == null || sources.isEmpty()) {
            return Collections.emptyList();
        }
        return sources.stream().map(item -> to(item, targetClass)).collect(Collectors.toList());
    }

    public static void validate(Class<?> sourceClass, Class<?> targetClass) {
        validate(sourceClass, targetClass, Collections.emptySet());
    }

    public static void validate(Class<?> sourceClass, Class<?> targetClass, Set<String> ignoredFields) {
        Map<String, Field> sourceFields = getAllFields(sourceClass);
        Map<String, Field> targetFields = getAllFields(targetClass);

        Set<String> mergedIgnored = new HashSet<>(DEFAULT_IGNORED_FIELDS);
        if (ignoredFields != null) {
            mergedIgnored.addAll(ignoredFields);
        }

        for (Map.Entry<String, Field> entry : sourceFields.entrySet()) {
            String fieldName = entry.getKey();
            Field sourceField = entry.getValue();

            if (mergedIgnored.contains(fieldName)) {
                continue;
            }

            Field targetField = targetFields.get(fieldName);
            if (targetField == null) {
                continue;
            }

            Class<?> sourceType = wrap(sourceField.getType());
            Class<?> targetType = wrap(targetField.getType());
            if (!isCompatible(sourceType, targetType)) {
                String message = String.format(
                        "Bean转换字段类型不匹配: %s.%s(%s) -> %s.%s(%s)",
                        sourceClass.getSimpleName(), fieldName, sourceType.getName(),
                        targetClass.getSimpleName(), fieldName, targetType.getName()
                );
                throw new BeanConvertException(message);
            }
        }
    }

    private static Map<String, Field> getAllFields(Class<?> type) {
        return FIELD_CACHE.computeIfAbsent(type, clazz -> {
            Map<String, Field> fieldMap = new LinkedHashMap<>();
            Class<?> current = clazz;
            while (current != null && current != Object.class) {
                for (Field field : current.getDeclaredFields()) {
                    if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) {
                        continue;
                    }
                    fieldMap.putIfAbsent(field.getName(), field);
                }
                current = current.getSuperclass();
            }
            return fieldMap;
        });
    }

    private static boolean isCompatible(Class<?> sourceType, Class<?> targetType) {
        if (targetType.isAssignableFrom(sourceType)) {
            return true;
        }
        if (sourceType == targetType) {
            return true;
        }
        if (Number.class.isAssignableFrom(sourceType) && Number.class.isAssignableFrom(targetType)) {
            return sourceType.equals(targetType);
        }
        return false;
    }

    private static Class<?> wrap(Class<?> type) {
        if (!type.isPrimitive()) {
            return type;
        }
        if (type == int.class) return Integer.class;
        if (type == long.class) return Long.class;
        if (type == double.class) return Double.class;
        if (type == float.class) return Float.class;
        if (type == boolean.class) return Boolean.class;
        if (type == byte.class) return Byte.class;
        if (type == short.class) return Short.class;
        if (type == char.class) return Character.class;
        return type;
    }
}
