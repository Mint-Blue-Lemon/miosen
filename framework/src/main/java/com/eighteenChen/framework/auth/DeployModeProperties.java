package com.eighteenChen.framework.auth;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 部署模式配置属性
 * 支持 gateway（网关模式）和 standalone（单体模式）两种部署方式
 */
@Data
@Component
@ConfigurationProperties(prefix = "miosen.deploy")
public class DeployModeProperties {

    /**
     * 部署模式：gateway / standalone
     */
    private String mode = "gateway";

    /**
     * JWT 相关配置
     */
    private Jwt jwt = new Jwt();

    @Data
    public static class Jwt {
        /**
         * JWT 签名密钥（Base64 编码）
         */
        private String secret;

        /**
         * JWT 过期时间
         */
        private String expireTime = "24h";

    }

    public boolean isStandaloneMode() {
        return "standalone".equalsIgnoreCase(mode);
    }

    public boolean isGatewayMode() {
        return "gateway".equalsIgnoreCase(mode);
    }
}
