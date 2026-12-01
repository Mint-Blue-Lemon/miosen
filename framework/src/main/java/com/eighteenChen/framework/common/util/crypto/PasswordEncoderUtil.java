package com.eighteenChen.framework.common.util.crypto;

import cn.hutool.crypto.digest.BCrypt;

public class PasswordEncoderUtil {

    private PasswordEncoderUtil() {
    }

    public static void main(String[] args) {
        if (args.length != 1 || args[0].isBlank()) {
            throw new IllegalArgumentException("用法: PasswordEncoderUtil <明文密码>");
        }
        System.out.println(BCrypt.hashpw(args[0], BCrypt.gensalt()));
    }
}
