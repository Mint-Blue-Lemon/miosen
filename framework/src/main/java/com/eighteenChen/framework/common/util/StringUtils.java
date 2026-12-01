package com.eighteenChen.framework.common.util;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 字符串工具类
 */
public class StringUtils {

    private static final Pattern CAMEL_PATTERN = Pattern.compile("_(\\w)");
    private static final Pattern SNAKE_PATTERN = Pattern.compile("[A-Z]");

    /** 判断是否为空或空白 */
    public static boolean isBlank(String str) {
        return str == null || str.trim().isEmpty();
    }

    /** 判断是否不为空且不为空白 */
    public static boolean isNotBlank(String str) {
        return !isBlank(str);
    }

    /** 如果为空返回默认值 */
    public static String defaultIfBlank(String str, String defaultValue) {
        return isBlank(str) ? defaultValue : str;
    }

    /** 生成 UUID（无横杠） */
    public static String uuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** 生成短 UUID（8位） */
    public static String shortUuid() {
        return uuid().substring(0, 8);
    }

    /** 下划线转驼峰 */
    public static String toCamelCase(String name) {
        if (name == null) return null;
        Matcher matcher = CAMEL_PATTERN.matcher(name.toLowerCase());
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(sb, matcher.group(1).toUpperCase());
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /** 驼峰转下划线 */
    public static String toSnakeCase(String name) {
        if (name == null) return null;
        Matcher matcher = SNAKE_PATTERN.matcher(name);
        StringBuilder sb = new StringBuilder();
        while (matcher.find()) {
            matcher.appendReplacement(sb, "_" + matcher.group().toLowerCase());
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /** 截断字符串，超出部分用省略号 */
    public static String truncate(String str, int maxLength) {
        if (str == null) return null;
        if (str.length() <= maxLength) return str;
        return str.substring(0, maxLength) + "...";
    }

    /** 隐藏手机号中间四位 */
    public static String maskPhone(String phone) {
        if (isBlank(phone) || phone.length() < 7) return phone;
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /** 隐藏邮箱用户名部分 */
    public static String maskEmail(String email) {
        if (isBlank(email) || !email.contains("@")) return email;
        int atIndex = email.indexOf("@");
        if (atIndex <= 2) return email;
        return email.substring(0, 2) + "***" + email.substring(atIndex);
    }

    /** 首字母大写 */
    public static String capitalize(String str) {
        if (isBlank(str)) return str;
        return str.substring(0, 1).toUpperCase() + str.substring(1);
    }

    /** 反转字符串 */
    public static String reverse(String str) {
        if (str == null) return null;
        return new StringBuilder(str).reverse().toString();
    }

    /** 重复字符串 */
    public static String repeat(String str, int count) {
        if (str == null || count <= 0) return "";
        return str.repeat(count);
    }

    /** 计算字符串实际长度（中文算2，英文算1） */
    public static int realLength(String str) {
        if (isBlank(str)) return 0;
        int length = 0;
        for (char c : str.toCharArray()) {
            length += Character.toString(c).getBytes().length > 1 ? 2 : 1;
        }
        return length;
    }
}
