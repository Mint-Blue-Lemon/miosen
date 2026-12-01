package com.eighteenChen.framework.common.util;

/**
 * 布尔工具类
 */
public class BooleanUtils {

    /** 判断是否为 true */
    public static boolean isTrue(Boolean value) {
        return Boolean.TRUE.equals(value);
    }

    /** 判断是否为 false */
    public static boolean isFalse(Boolean value) {
        return Boolean.FALSE.equals(value);
    }

    /** 判断是否为 null 或 false */
    public static boolean isNullOrFalse(Boolean value) {
        return !isTrue(value);
    }

    /** 安全转 boolean（支持多种格式） */
    public static boolean toBoolean(Object obj) {
        if (obj == null) return false;
        if (obj instanceof Boolean) return (Boolean) obj;
        String str = obj.toString().trim().toLowerCase();
        return "true".equals(str) || "1".equals(str) || "yes".equals(str) || "on".equals(str);
    }

    /** boolean 转 int（true=1, false=0） */
    public static int toInt(boolean value) {
        return value ? 1 : 0;
    }

    /** int 转 boolean（0=false, 其他=true） */
    public static boolean toBoolean(int value) {
        return value != 0;
    }

    /** 三元运算简化 */
    public static <T> T ifElse(boolean condition, T trueValue, T falseValue) {
        return condition ? trueValue : falseValue;
    }
}
