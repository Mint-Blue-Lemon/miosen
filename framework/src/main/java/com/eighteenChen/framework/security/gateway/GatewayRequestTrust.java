package com.eighteenChen.framework.security.gateway;

import cn.hutool.core.util.StrUtil;
import org.apache.commons.codec.binary.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;

/**
 * 为 Gateway 注入的身份请求头签名，使下游服务可以拒绝伪造的直连请求。
 */
public final class GatewayRequestTrust {

    public static final long DEFAULT_MAX_AGE_MILLIS = 60_000L;

    private GatewayRequestTrust() {
    }

    public static String sign(String secret, String timestamp, String method, String requestUri,
                              String userId, String tenantId, String role, String roles) {
        return signValues(secret, timestamp, method, requestUri, userId, tenantId, role, roles);
    }

    public static boolean verify(String secret, String timestamp, String signature, String method, String requestUri,
                                 String userId, String tenantId, String role, String roles) {
        return verifyValues(secret, timestamp, signature, method, requestUri, userId, tenantId, role, roles);
    }

    static String signValues(String secret, String timestamp, String... values) {
        if (StrUtil.isBlank(secret) || StrUtil.isBlank(timestamp)) {
            return null;
        }
        try {
            byte[] key = Base64.decodeBase64(secret);
            if (key.length == 0) {
                return null;
            }
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(key, "HmacSHA256"));
            byte[] signature = mac.doFinal(payload(timestamp, values).getBytes(StandardCharsets.UTF_8));
            return Base64.encodeBase64URLSafeString(signature);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Unable to sign trusted request", e);
        }
    }

    static boolean verifyValues(String secret, String timestamp, String signature, String... values) {
        if (StrUtil.isBlank(timestamp) || StrUtil.isBlank(signature)) {
            return false;
        }
        try {
            long requestTime = Long.parseLong(timestamp);
            long now = System.currentTimeMillis();
            if (requestTime < now - DEFAULT_MAX_AGE_MILLIS
                    || requestTime > now + DEFAULT_MAX_AGE_MILLIS) {
                return false;
            }
        } catch (NumberFormatException e) {
            return false;
        }

        String expected = signValues(secret, timestamp, values);
        return expected != null && MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                signature.getBytes(StandardCharsets.UTF_8));
    }

    private static String payload(String timestamp, String... values) {
        StringBuilder payload = new StringBuilder(value(timestamp));
        for (String item : values) {
            payload.append('\n').append(value(item));
        }
        return payload.toString();
    }

    private static String value(String value) {
        return value == null ? "" : value;
    }
}
