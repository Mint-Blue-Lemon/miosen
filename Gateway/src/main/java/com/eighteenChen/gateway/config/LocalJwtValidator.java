package com.eighteenChen.gateway.config;

import com.alibaba.cloud.commons.lang.StringUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Base64;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.util.Collection;
import java.util.Date;
import java.util.stream.Collectors;

/**
 * 本地JWT验证器
 * 避免跨服务调用的阻塞问题
 *
 * @author qiemengyan
 */
@Component
@RefreshScope
@Slf4j
public class LocalJwtValidator {

    private final TenantProperties tenantProperties;

    public LocalJwtValidator(TenantProperties tenantProperties) {
        this.tenantProperties = tenantProperties;
    }

    // 由环境变量或新的 Nacos 公共配置提供。
    @Value("${miosen.deploy.jwt.secret:}")
    private String secret;

    @Value("${miosen.deploy.jwt.expire-time:24h}")
    private String expireTime;

    /**
     * 验证JWT token
     * @param token JWT 令牌
     * @return 是否有效
     */
    public boolean validateToken(String token) {
        if (StringUtils.isBlank(token)) {
            log.warn("Token为空");
            return false;
        }

        try {
            Claims claims = parseJWT(token);
            if (claims == null) {
                log.warn("Token解析失败");
                return false;
            }

            // 检查token是否过期
            Date expiration = claims.getExpiration();
            if (expiration != null && expiration.before(new Date())) {
                log.warn("Token已过期，过期时间: {}, 当前时间: {}", expiration, new Date());
                return false;
            }

            Long tenantId = extractTenantId(claims);
            if (tenantProperties.isEnabled() && !isValidTenantId(tenantId)) {
                log.warn("Token缺少有效租户声明");
                return false;
            }

            log.debug("Token验证成功，用户ID: {}, 租户ID: {}", claims.getId(), tenantId);
            return true;

        } catch (ExpiredJwtException e) {
            log.warn("Token已过期: {}", e.getMessage());
            return false;
        } catch (Exception e) {
            log.error("Token验证失败: {}", e.getMessage(), e);
            return false;
        }
    }

    /**
     * 从token中获取用户ID
     * @param token JWT 令牌
     * @return 用户ID
     */
    public Long getUserIdFromToken(String token) {
        try {
            Claims claims = parseJWT(token);
            if (claims != null) {
                return Long.parseLong(claims.getId());
            }
        } catch (Exception e) {
            log.error("从token中获取用户ID失败: {}", e.getMessage(), e);
        }
        return null;
    }

    /**
     * 从token中获取用户角色
     * @param token JWT 令牌
     * @return 用户角色
     */
    public String getRoleFromToken(String token) {
        try {
            Claims claims = parseJWT(token);
            if (claims != null) {
                return claims.getSubject();
            }
        } catch (Exception e) {
            log.error("从token中获取用户角色失败: {}", e.getMessage(), e);
        }
        return null;
    }

    /**
     * 从token中获取用户所有角色（逗号分隔）
     * @param token JWT 令牌
     * @return 用户角色列表字符串
     */
    public String getRolesFromToken(String token) {
        try {
            Claims claims = parseJWT(token);
            if (claims != null) {
                Object roles = claims.get("roles");
                if (roles instanceof Collection<?> roleCollection) {
                    return roleCollection.stream()
                            .map(String::valueOf)
                            .collect(Collectors.joining(","));
                }
                if (roles != null) {
                    return roles.toString();
                }
                return claims.getSubject();
            }
        } catch (Exception e) {
            log.error("从token中获取用户角色列表失败: {}", e.getMessage(), e);
        }
        return null;
    }

    /**
     * 从 token 中获取租户 ID
     */
    public Long getTenantIdFromToken(String token) {
        if (!tenantProperties.isEnabled()) {
            return null;
        }
        try {
            Long tenantId = extractTenantId(parseJWT(token));
            return isValidTenantId(tenantId) ? tenantId : null;
        } catch (Exception e) {
            log.error("从token中获取租户ID失败: {}", e.getMessage());
        }
        return null;
    }

    private Long extractTenantId(Claims claims) {
        if (claims == null) {
            return null;
        }
        Object value = claims.get("tenantId");
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value != null) {
            try {
                return Long.parseLong(value.toString());
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return null;
    }

    private boolean isValidTenantId(Long tenantId) {
        return tenantId != null && tenantId > 0;
    }

    /**
     * 解析JWT token
     * @param jwt JWT 令牌
     * @return Claims对象
     */
    private Claims parseJWT(String jwt) {
        try {
            SecretKey key = generalKey();
            return Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(jwt)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            // 对于过期的token，我们仍然可以解析出claims，但会抛出异常
            // 这里我们捕获异常并返回claims，让上层处理过期逻辑
            log.debug("JWT已过期，但可以解析claims: {}", e.getMessage());
            return e.getClaims();
        } catch (Exception e) {
            log.error("JWT解析失败: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 生成签名密钥
     * @return 签名密钥
     */
    private SecretKey generalKey() {
        byte[] encodedKey = Base64.decodeBase64(secret);
        return Keys.hmacShaKeyFor(encodedKey);
    }
}
