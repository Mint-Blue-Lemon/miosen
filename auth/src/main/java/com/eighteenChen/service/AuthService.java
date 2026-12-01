package com.eighteenChen.service;

import com.alibaba.cloud.commons.lang.StringUtils;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Base64;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.LoginUserSessionCodec;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.LoginUser;
import com.eighteenChen.TokenResponse;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Service;
import com.eighteenChen.framework.common.util.time.TokenTimeUtil;
import com.eighteenChen.framework.web.aspect.DeviceAspect;
import com.eighteenChen.framework.web.aspect.IpAspect;

import org.springframework.beans.factory.annotation.Value;

import jakarta.annotation.Resource;
import javax.crypto.SecretKey;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 认证服务
 * 支持长短令牌机制：Access Token（短有效期）+ Refresh Token（长有效期）
 *
 * @author qiemengyan
 */
@Service
@RefreshScope
@Slf4j
public class AuthService {

    private final TenantProperties tenantProperties;

    public AuthService(TenantProperties tenantProperties){
        this.tenantProperties = tenantProperties;
      log.info("token生成与验证服务加载（支持长短令牌机制）");
    }

    // 由环境变量或新的 Nacos 公共配置提供。
    @Value("${miosen.deploy.jwt.secret:}")
    private String jwtSecret;

    @Resource
    private RedisUtils redisUtils;

    // ==================== 长短令牌核心方法 ====================

    /**
     * 登录 - 生成双Token
     * @param account 登录用户信息
     * @return TokenResponse 包含 accessToken 和 refreshToken
     */
    public TokenResponse login(LoginUser account) {
        Long userId = account.getId();
        String device = account.getDevice();
        String ip = account.getIp();

        // 清除该用户该设备的旧Token
        clearOldTokens(userId, device, ip);

        // 生成 Access Token (JWT, 短有效期)
        Long accessTokenTtl = TokenTimeUtil.getAccessTokenMillisecondsTime();
        String accessToken = createJWT(userId, "robot", account.getRole(),
                account.getRoleFlags(), account.getTenantId(), accessTokenTtl);

        // 生成 Refresh Token (UUID, 长有效期)
        String refreshToken = UUID.randomUUID().toString();
        Long refreshTokenTtl = TokenTimeUtil.getRefreshTokenMillisecondsTime();

        // 存储 Access Token
        redisUtils.setEx(RedisKeys.userToken(userId, device, ip), accessToken, accessTokenTtl, TimeUnit.MILLISECONDS);

        // 存储 Refresh Token（关联 userId:device:ip）
        String refreshTokenValue = userId + ":" + device + ":" + ip;
        redisUtils.setEx(RedisKeys.userRefresh(refreshToken), refreshTokenValue, refreshTokenTtl, TimeUnit.MILLISECONDS);

        // 存储反向索引（用于按用户吊销）
        redisUtils.setEx(RedisKeys.userRefreshIndex(userId, device, ip), refreshToken, refreshTokenTtl, TimeUnit.MILLISECONDS);

        // 存储用户信息
        redisUtils.setEx(RedisKeys.user(userId), LoginUserSessionCodec.encode(account),
                refreshTokenTtl, TimeUnit.MILLISECONDS);

        Long expiresIn = TokenTimeUtil.getAccessTokenExpireSeconds();

        log.info("登录成功，生成双Token，用户ID: {}, 设备: {}, IP: {}, AccessToken过期: {}秒",
                userId, device, ip, expiresIn);

        return new TokenResponse(accessToken, refreshToken, expiresIn);
    }

    /**
     * 刷新Access Token（带轮转，原子操作防止竞态）
     * @param refreshTokenStr 刷新令牌
     * @return TokenResponse 包含新的 accessToken 和 refreshToken
     */
    public TokenResponse refreshAccessToken(String refreshTokenStr) {
        if (StringUtils.isBlank(refreshTokenStr)) {
            log.warn("Refresh Token为空");
            return null;
        }

        // 原子性地获取并删除 Refresh Token（防止并发重放）
        String refreshTokenKey = RedisKeys.userRefresh(refreshTokenStr);
        // GETDEL（Lua 原子）：并发刷新时只有一个请求能拿到值
        String refreshTokenValue = redisUtils.getAndDelete(refreshTokenKey);

        if (refreshTokenValue == null) {
            log.warn("Refresh Token无效或已过期");
            return null;
        }

        // 立即删除旧 Refresh Token（先删再处理，防止并发重放）
        // 旧 Refresh Token 已由 GETDEL 原子消费，不再重复删除

        // 解析 userId:device:ip
        String[] parts = refreshTokenValue.split(":");
        if (parts.length < 3) {
            log.warn("Refresh Token格式错误");
            return null;
        }

        Long userId;
        try {
            userId = Long.parseLong(parts[0]);
        } catch (NumberFormatException e) {
            log.warn("Refresh Token中userId格式错误");
            return null;
        }
        String device = parts[1];
        String ip = parts[2];

        // 删除旧的反向索引和 Access Token
        redisUtils.delete(RedisKeys.userRefreshIndex(userId, device, ip));
        redisUtils.delete(RedisKeys.userToken(userId, device, ip));

        // 从 Redis 获取用户信息
        String userJson = redisUtils.get(RedisKeys.user(userId));

        LoginUser user = null;
        if (userJson != null) {
            try {
                user = LoginUserSessionCodec.decode(userJson);
            } catch (Exception e) {
                log.warn("解析用户信息失败: {}", e.getMessage());
            }
        }
        if (user == null) {
            log.warn("用户信息已过期，无法刷新 Access Token，用户ID: {}", userId);
            return null;
        }

        // 生成新的 Access Token
        Long accessTokenTtl = TokenTimeUtil.getAccessTokenMillisecondsTime();
        String newAccessToken = createJWT(userId, "robot", user.getRole(),
                user.getRoleFlags(), user.getTenantId(), accessTokenTtl);

        // 生成新的 Refresh Token
        String newRefreshToken = UUID.randomUUID().toString();
        Long refreshTokenTtl = TokenTimeUtil.getRefreshTokenMillisecondsTime();

        // 存储新的 Access Token
        redisUtils.setEx(RedisKeys.userToken(userId, device, ip), newAccessToken, accessTokenTtl, TimeUnit.MILLISECONDS);

        // 存储新的 Refresh Token
        redisUtils.setEx(RedisKeys.userRefresh(newRefreshToken), refreshTokenValue, refreshTokenTtl, TimeUnit.MILLISECONDS);

        // 存储新的反向索引
        redisUtils.setEx(RedisKeys.userRefreshIndex(userId, device, ip), newRefreshToken, refreshTokenTtl, TimeUnit.MILLISECONDS);

        // 刷新用户信息 TTL
        if (userJson != null) {
            redisUtils.expire(RedisKeys.user(userId), refreshTokenTtl, TimeUnit.MILLISECONDS);
        }

        Long expiresIn = TokenTimeUtil.getAccessTokenExpireSeconds();

        log.debug("Token刷新成功（轮转），用户ID: {}, 设备: {}, IP: {}", userId, device, ip);

        return new TokenResponse(newAccessToken, newRefreshToken, expiresIn);
    }

    /**
     * 验证 Access Token（含 Redis 检查）
     * @param accessToken 访问令牌
     * @return 是否有效
     */
    public boolean validateAccessToken(String accessToken) {
        if (StringUtils.isBlank(accessToken)) {
            return false;
        }

        // 1. 验证 JWT 签名和过期时间
        Claims claims;
        try {
            claims = parseJWT(accessToken);
        } catch (ExpiredJwtException e) {
            log.debug("Access Token已过期");
            return false;
        } catch (Exception e) {
            log.warn("Access Token解析失败: {}", e.getMessage());
            return false;
        }

        if (claims == null) {
            return false;
        }

        // 2. 检查 Redis 中是否存在（未被吊销）
        String userId = claims.getId();
        String device = DeviceAspect.getDevice();
        String ip = IpAspect.getIp();
        String tokenKey = RedisKeys.userToken(Long.parseLong(userId), device, ip);

        if (redisUtils.hasKey(tokenKey)) {
            // 刷新 Access Token 的 TTL（滑动过期）
            redisUtils.expire(tokenKey, TokenTimeUtil.getAccessTokenMillisecondsTime(), TimeUnit.MILLISECONDS);
            return true;
        }

        log.debug("Access Token在Redis中不存在（可能已吊销），用户ID: {}", userId);
        return false;
    }

    /**
     * 验证 Refresh Token
     * @param refreshTokenStr 刷新令牌
     * @return 是否有效
     */
    public boolean validateRefreshToken(String refreshTokenStr) {
        if (StringUtils.isBlank(refreshTokenStr)) {
            return false;
        }
        return redisUtils.hasKey(RedisKeys.userRefresh(refreshTokenStr));
    }

    /**
     * 吊销用户的所有Token（Access + Refresh + UserInfo）
     * 通过反向索引找到 Refresh Token 并删除
     * @param userId 用户ID
     * @param device 设备
     * @param ip IP地址
     */
    public void invalidateAllTokens(Long userId, String device, String ip) {
        redisUtils.delete(RedisKeys.userToken(userId, device, ip));
        // 通过反向索引找到并删除 Refresh Token
        String refreshToken = redisUtils.get(RedisKeys.userRefreshIndex(userId, device, ip));
        if (refreshToken != null) {
            redisUtils.delete(RedisKeys.userRefresh(refreshToken));
            redisUtils.delete(RedisKeys.userRefreshIndex(userId, device, ip));
        }
        redisUtils.delete(RedisKeys.user(userId));
        log.info("已吊销用户所有Token，用户ID: {}, 设备: {}, IP: {}", userId, device, ip);
    }

    /**
     * 通过 Access Token 和 Refresh Token 吊销所有令牌
     * @param accessToken 当前 Access Token（用于提取 userId）
     * @param refreshTokenStr 当前 Refresh Token（可选，直接删除）
     */
    public void invalidateAllTokens(String accessToken, String refreshTokenStr) {
        Long userId = getUserIdFromToken(accessToken);
        if (userId == null && StringUtils.isNotBlank(refreshTokenStr)) {
            // Access Token 已过期时仍允许退出登录：改用 Refresh Token 反查归属用户
            userId = resolveUserIdFromRefreshToken(refreshTokenStr);
        }
        if (StringUtils.isNotBlank(refreshTokenStr)) {
            redisUtils.delete(RedisKeys.userRefresh(refreshTokenStr));
        }
        if (userId == null) {
            log.warn("吊销令牌失败：Access Token 与 Refresh Token 都无法解析出用户ID");
            return;
        }
        int removed = revokeUserSessions(userId);
        log.info("已吊销用户全部会话，用户ID: {}, 清理条目数: {}", userId, removed);
    }

    /**
     * 按用户ID吊销其全部会话（Access Token / Refresh Token / 用户会话缓存）。
     *
     * <p>不能用 DeviceAspect/IpAspect 重建 key：退出登录请求的 device/ip 与登录时不一定一致
     * （UA 变化、代理、NAT），会删错 key 导致 token 仍然有效，因此这里按 userId 扫描全部维度。</p>
     *
     * @param userId 用户ID
     * @return 清理的 Redis 条目数
     */
    public int revokeUserSessions(Long userId) {
        if (userId == null) {
            return 0;
        }
        String prefix = redisUtils.getPrefix() == null ? "" : redisUtils.getPrefix();
        int removed = 0;
        for (String rawKey : redisUtils.scanKeys(RedisKeys.userRefreshIndex(userId, "*", "*"))) {
            String refreshToken = redisUtils.get(stripPrefix(prefix, rawKey));
            if (StringUtils.isNotBlank(refreshToken)) {
                redisUtils.delete(RedisKeys.userRefresh(refreshToken));
            }
            redisUtils.deleteRawKeys(List.of(rawKey));
            removed++;
        }
        Set<String> tokenKeys = redisUtils.scanKeys(RedisKeys.userToken(userId, "*", "*"));
        if (!tokenKeys.isEmpty()) {
            redisUtils.deleteRawKeys(tokenKeys);
            removed += tokenKeys.size();
        }
        redisUtils.delete(RedisKeys.user(userId));
        return removed;
    }

    /**
     * 通过 Refresh Token 的存储值（userId:device:ip）反查用户ID
     */
    private Long resolveUserIdFromRefreshToken(String refreshTokenStr) {
        String refreshTokenValue = redisUtils.get(RedisKeys.userRefresh(refreshTokenStr));
        if (StringUtils.isBlank(refreshTokenValue)) {
            return null;
        }
        String[] parts = refreshTokenValue.split(":");
        if (parts.length < 1) {
            return null;
        }
        try {
            return Long.parseLong(parts[0]);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /**
     * 去掉 RedisUtils 自动附加的服务前缀
     */
    private String stripPrefix(String prefix, String rawKey) {
        if (rawKey == null) {
            return null;
        }
        return rawKey.startsWith(prefix) ? rawKey.substring(prefix.length()) : rawKey;
    }

    // ==================== 工具方法 ====================

    /**
     * 由字符串生成加密key
     */
    private SecretKey generalKey(){
        byte[] encodedKey = Base64.decodeBase64(jwtSecret);
        return Keys.hmacShaKeyFor(encodedKey);
    }

    /**
     * 创建包含租户和多角色声明的 JWT
     */
    public String createJWT(Long id, String issuer, String role, Collection<String> roles,
                            Long tenantId, long ttlMillis) {
        boolean validTenantId = tenantId != null && tenantId > 0;
        if (tenantProperties.isEnabled() && !validTenantId) {
            throw new IllegalArgumentException("JWT tenantId claim is required");
        }
        long nowMillis = System.currentTimeMillis();
        Date now = new Date(nowMillis);
        SecretKey key = generalKey();
        List<String> roleClaims = roles == null
                ? Collections.emptyList()
                : roles.stream().filter(StringUtils::isNotBlank).distinct().toList();
        String primaryRole = StringUtils.isNotBlank(role)
                ? role
                : roleClaims.stream().findFirst().orElse(null);

        JwtBuilder builder = Jwts.builder()
                .id(id.toString())
                .issuedAt(now)
                .issuer(issuer)
                .subject(primaryRole)
                .claim("roles", roleClaims)
                .signWith(key);
        if (tenantProperties.isEnabled() && validTenantId) {
            builder.claim("tenantId", tenantId);
        }

        if (ttlMillis >= 0) {
            long expMillis = nowMillis + ttlMillis;
            Date exp = new Date(expMillis);
            builder.expiration(exp);
        }
        return builder.compact();
    }

    /**
     * 解密JWT
     */
    public Claims parseJWT(String jwt) {
        SecretKey key = generalKey();
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(jwt)
                .getPayload();
    }

    /**
     * 从token中获取用户ID
     */
    public Long getUserIdFromToken(String token) {
        try {
            Claims claims = parseJWT(token);
            return Long.parseLong(claims.getId());
        } catch (Exception e) {
            log.warn("从token中获取用户ID失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 从token中获取用户角色
     */
    public String getRoleFromToken(String token) {
        try {
            Claims claims = parseJWT(token);
            return claims.getSubject();
        } catch (Exception e) {
            log.warn("从token中获取用户角色失败: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 使单个token失效
     */
    public boolean invalidateToken(String token) {
        Long userId = getUserIdFromToken(token);
        if (userId == null) {
            log.warn("使token失效失败: 无法解析用户ID");
            return false;
        }
        int removed = revokeUserSessions(userId);
        log.debug("Token已失效，用户ID: {}, 清理条目数: {}", userId, removed);
        return true;
    }

    /**
     * 清除用户旧Token（含反向索引）
     */
    private void clearOldTokens(Long userId, String device, String ip) {
        redisUtils.delete(RedisKeys.userToken(userId, device, ip));
        // 通过反向索引清除旧 Refresh Token
        String oldRefreshToken = redisUtils.get(RedisKeys.userRefreshIndex(userId, device, ip));
        if (oldRefreshToken != null) {
            redisUtils.delete(RedisKeys.userRefresh(oldRefreshToken));
            redisUtils.delete(RedisKeys.userRefreshIndex(userId, device, ip));
        }
    }
}
