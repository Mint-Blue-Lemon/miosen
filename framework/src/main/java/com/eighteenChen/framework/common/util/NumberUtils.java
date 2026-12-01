package com.eighteenChen.framework.common.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;

/**
 * 数字工具类
 */
public class NumberUtils {

    /** 安全转 int（异常返回默认值） */
    public static int toInt(Object obj, int defaultValue) {
        if (obj == null) return defaultValue;
        if (obj instanceof Number) return ((Number) obj).intValue();
        try {
            return Integer.parseInt(obj.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** 安全转 long（异常返回默认值） */
    public static long toLong(Object obj, long defaultValue) {
        if (obj == null) return defaultValue;
        if (obj instanceof Number) return ((Number) obj).longValue();
        try {
            return Long.parseLong(obj.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** 安全转 double（异常返回默认值） */
    public static double toDouble(Object obj, double defaultValue) {
        if (obj == null) return defaultValue;
        if (obj instanceof Number) return ((Number) obj).doubleValue();
        try {
            return Double.parseDouble(obj.toString().trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** 保留小数位（四舍五入） */
    public static double round(double value, int scale) {
        if (scale < 0) scale = 0;
        return BigDecimal.valueOf(value).setScale(scale, RoundingMode.HALF_UP).doubleValue();
    }

    /** 格式化数字（如 1,234,567） */
    public static String format(long number) {
        return DecimalFormat.getInstance().format(number);
    }

    /** 格式化数字（保留指定小数位） */
    public static String format(double number, int scale) {
        StringBuilder pattern = new StringBuilder("#,##0");
        if (scale > 0) {
            pattern.append(".");
            for (int i = 0; i < scale; i++) pattern.append("0");
        }
        return new DecimalFormat(pattern.toString()).format(number);
    }

    /** 百分比格式化 */
    public static String toPercent(double value, int scale) {
        return BigDecimal.valueOf(value * 100)
                .setScale(scale, RoundingMode.HALF_UP)
                .toPlainString() + "%";
    }

    /** 两个 double 相加（避免浮点精度问题） */
    public static double add(double a, double b) {
        return BigDecimal.valueOf(a).add(BigDecimal.valueOf(b)).doubleValue();
    }

    /** 两个 double 相减 */
    public static double subtract(double a, double b) {
        return BigDecimal.valueOf(a).subtract(BigDecimal.valueOf(b)).doubleValue();
    }

    /** 两个 double 相乘 */
    public static double multiply(double a, double b) {
        return BigDecimal.valueOf(a).multiply(BigDecimal.valueOf(b)).doubleValue();
    }

    /** 两个 double 相除（指定精度） */
    public static double divide(double a, double b, int scale) {
        if (b == 0) throw new ArithmeticException("除数不能为零");
        return BigDecimal.valueOf(a).divide(BigDecimal.valueOf(b), scale, RoundingMode.HALF_UP).doubleValue();
    }

    /** 判断是否在范围内 */
    public static boolean between(long value, long min, long max) {
        return value >= min && value <= max;
    }

    /** 取最大值 */
    public static int max(int... values) {
        int max = Integer.MIN_VALUE;
        for (int v : values) {
            if (v > max) max = v;
        }
        return max;
    }

    /** 取最小值 */
    public static int min(int... values) {
        int min = Integer.MAX_VALUE;
        for (int v : values) {
            if (v < min) min = v;
        }
        return min;
    }

    /** 限制值在范围内 */
    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /** 限制值在范围内 */
    public static long clamp(long value, long min, long max) {
        return Math.max(min, Math.min(max, value));
    }
}
