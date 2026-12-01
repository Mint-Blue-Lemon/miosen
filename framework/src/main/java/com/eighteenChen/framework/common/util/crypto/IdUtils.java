package com.eighteenChen.framework.common.util.crypto;

import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicLong;

/**
 * ID 生成工具类
 */
public class IdUtils {

    private static final AtomicLong SEQUENCE = new AtomicLong(0);
    private static final char[] HEX_CHARS = "0123456789abcdef".toCharArray();

    /** 生成 UUID（无横杠，32位） */
    public static String uuid() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** 生成短 UUID（8位） */
    public static String shortUuid() {
        return uuid().substring(0, 8);
    }

    /** 生成雪花 ID（简化版，基于时间戳+序列号） */
    public static long snowflakeId() {
        long timestamp = System.currentTimeMillis();
        long sequence = SEQUENCE.incrementAndGet() % 4096;
        return (timestamp << 22) | sequence;
    }

    /** 生成随机数字字符串 */
    public static String randomNumeric(int length) {
        if (length <= 0) return "";
        StringBuilder sb = new StringBuilder(length);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < length; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }

    /** 生成随机字母数字字符串 */
    public static String randomAlphanumeric(int length) {
        if (length <= 0) return "";
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        StringBuilder sb = new StringBuilder(length);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }

    /** 生成随机字母字符串（仅字母） */
    public static String randomAlpha(int length) {
        if (length <= 0) return "";
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
        StringBuilder sb = new StringBuilder(length);
        ThreadLocalRandom random = ThreadLocalRandom.current();
        for (int i = 0; i < length; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }

    /** 生成随机 HEX 字符串 */
    public static String randomHex(int length) {
        if (length <= 0) return "";
        byte[] bytes = new byte[(length + 1) / 2];
        ThreadLocalRandom.current().nextBytes(bytes);
        StringBuilder sb = new StringBuilder(length);
        for (byte b : bytes) {
            sb.append(HEX_CHARS[(b >> 4) & 0x0F]);
            if (sb.length() < length) {
                sb.append(HEX_CHARS[b & 0x0F]);
            }
        }
        return sb.toString();
    }

    /** 生成订单号（时间戳+随机数） */
    public static String orderNo() {
        return System.currentTimeMillis() + randomNumeric(4);
    }

    /** 生成业务编号（前缀+时间戳+随机数） */
    public static String bizNo(String prefix) {
        return prefix + System.currentTimeMillis() + randomNumeric(4);
    }
}
