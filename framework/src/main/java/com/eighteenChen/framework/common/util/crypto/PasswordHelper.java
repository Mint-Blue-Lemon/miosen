package com.eighteenChen.framework.common.util.crypto;

import cn.hutool.crypto.digest.BCrypt;

/**
 * 密码工具类，使用BCrypt进行密码哈希
 * 兼容旧的MD5密码，登录时自动迁移
 */
public class PasswordHelper {

    private static final String BCRYPT_PREFIX = "$2a$";

    /**
     * 使用BCrypt对密码进行哈希
     * @param rawPassword 原始密码
     * @return BCrypt哈希值
     */
    public static String hashPassword(String rawPassword) {
        return BCrypt.hashpw(rawPassword, BCrypt.gensalt());
    }

    /**
     * 验证密码是否匹配
     * @param rawPassword 原始密码
     * @param storedHash 存储的哈希值（支持BCrypt和MD5）
     * @return 是否匹配
     */
    public static boolean checkPassword(String rawPassword, String storedHash) {
        if (storedHash == null) {
            return false;
        }
        // BCrypt哈希以$2a$开头
        if (storedHash.startsWith(BCRYPT_PREFIX)) {
            return BCrypt.checkpw(rawPassword, storedHash);
        }
        // 兼容旧的MD5密码
        return cn.hutool.crypto.SecureUtil.md5(rawPassword).equals(storedHash);
    }

    /**
     * 判断是否为BCrypt哈希
     * @param hash 存储的哈希值
     * @return 是否为BCrypt
     */
    public static boolean isBCrypt(String hash) {
        return hash != null && hash.startsWith(BCRYPT_PREFIX);
    }
}
