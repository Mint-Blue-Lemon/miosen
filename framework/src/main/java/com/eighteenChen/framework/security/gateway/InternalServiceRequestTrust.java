package com.eighteenChen.framework.security.gateway;

import cn.hutool.core.util.StrUtil;

/**
 * 为网关部署模式下发起的服务间请求签名。
 */
public final class InternalServiceRequestTrust {

    private InternalServiceRequestTrust() {
    }

    public static String sign(String secret, String timestamp, String method, String requestUri,
                              String sourceService, String userId, String tenantId, String role, String roles) {
        if (StrUtil.isBlank(sourceService)) {
            return null;
        }
        return GatewayRequestTrust.signValues(
                secret, timestamp, normalizeMethod(method), requestUri, sourceService,
                userId, tenantId, role, roles);
    }

    public static boolean verify(String secret, String timestamp, String signature, String method, String requestUri,
                                 String sourceService, String userId, String tenantId, String role, String roles) {
        if (StrUtil.isBlank(sourceService)) {
            return false;
        }
        return GatewayRequestTrust.verifyValues(
                secret, timestamp, signature, normalizeMethod(method), requestUri, sourceService,
                userId, tenantId, role, roles);
    }

    private static String normalizeMethod(String method) {
        return method == null ? "" : method.toUpperCase();
    }
}
