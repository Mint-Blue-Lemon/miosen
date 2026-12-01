package com.eighteenChen.framework.common.util.validate;

import java.util.regex.Pattern;

/**
 * 数据校验工具类
 */
public class ValidateUtils {

    private static final Pattern MOBILE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[\\w.-]+@[\\w.-]+\\.[a-zA-Z]{2,}$");
    private static final Pattern IP_PATTERN = Pattern.compile("^((25[0-5]|2[0-4]\\d|[01]?\\d\\d?)\\.){3}(25[0-5]|2[0-4]\\d|[01]?\\d\\d?)$");
    private static final Pattern URL_PATTERN = Pattern.compile("^https?://[\\w.-]+(:\\d+)?(/.*)?$");
    private static final Pattern ID_CARD_PATTERN = Pattern.compile("^\\d{17}[\\dXx]$");
    private static final Pattern CHINESE_PATTERN = Pattern.compile("^[\\u4e00-\\u9fa5]+$");
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[a-zA-Z][a-zA-Z0-9_]{3,19}$");
    private static final Pattern STRONG_PASSWORD_PATTERN = Pattern.compile("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[@$!%*?&])[A-Za-z\\d@$!%*?&]{8,}$");

    /** 校验手机号 */
    public static boolean isMobile(String str) {
        return isNotBlank(str) && MOBILE_PATTERN.matcher(str).matches();
    }

    /** 校验邮箱 */
    public static boolean isEmail(String str) {
        return isNotBlank(str) && EMAIL_PATTERN.matcher(str).matches();
    }

    /** 校验 IP 地址 */
    public static boolean isIp(String str) {
        return isNotBlank(str) && IP_PATTERN.matcher(str).matches();
    }

    /** 校验 URL */
    public static boolean isUrl(String str) {
        return isNotBlank(str) && URL_PATTERN.matcher(str).matches();
    }

    /** 校验身份证号（简单校验） */
    public static boolean isIdCard(String str) {
        return isNotBlank(str) && ID_CARD_PATTERN.matcher(str).matches();
    }

    /** 校验是否全是中文 */
    public static boolean isChinese(String str) {
        return isNotBlank(str) && CHINESE_PATTERN.matcher(str).matches();
    }

    /** 校验用户名（字母开头，4-20位字母数字下划线） */
    public static boolean isUsername(String str) {
        return isNotBlank(str) && USERNAME_PATTERN.matcher(str).matches();
    }

    /** 校验强密码（至少8位，包含大小写字母、数字、特殊字符） */
    public static boolean isStrongPassword(String str) {
        return isNotBlank(str) && STRONG_PASSWORD_PATTERN.matcher(str).matches();
    }

    /** 校验是否是数字 */
    public static boolean isNumeric(String str) {
        if (isBlank(str)) return false;
        for (char c : str.toCharArray()) {
            if (!Character.isDigit(c)) return false;
        }
        return true;
    }

    /** 校验是否是整数（含负数） */
    public static boolean isInteger(String str) {
        if (isBlank(str)) return false;
        try {
            Integer.parseInt(str);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** 校验是否是长整数 */
    public static boolean isLong(String str) {
        if (isBlank(str)) return false;
        try {
            Long.parseLong(str);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** 校验是否是浮点数 */
    public static boolean isDouble(String str) {
        if (isBlank(str)) return false;
        try {
            Double.parseDouble(str);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    /** 校验字符串长度范围 */
    public static boolean isLengthBetween(String str, int min, int max) {
        if (str == null) return min == 0;
        int len = str.length();
        return len >= min && len <= max;
    }

    /** 校验值是否在范围内 */
    public static boolean isBetween(long value, long min, long max) {
        return value >= min && value <= max;
    }

    /** 校验是否为空 */
    public static boolean isBlank(String str) {
        return str == null || str.trim().isEmpty();
    }

    /** 校验是否不为空 */
    public static boolean isNotBlank(String str) {
        return !isBlank(str);
    }

    /** 校验是否是合法的日期格式 yyyy-MM-dd */
    public static boolean isDate(String str) {
        if (isBlank(str)) return false;
        return str.matches("^\\d{4}-\\d{2}-\\d{2}$");
    }

    /** 校验是否是合法的日期时间格式 yyyy-MM-dd HH:mm:ss */
    public static boolean isDateTime(String str) {
        if (isBlank(str)) return false;
        return str.matches("^\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2}$");
    }

    /** 校验是否是合法的 UUID 格式 */
    public static boolean isUuid(String str) {
        if (isBlank(str)) return false;
        return str.matches("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");
    }
}
