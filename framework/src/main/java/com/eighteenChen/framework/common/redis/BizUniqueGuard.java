package com.eighteenChen.framework.common.redis;

import com.eighteenChen.framework.common.exception.RateLimitException;
import com.eighteenChen.framework.common.response.Constants;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * 业务唯一性临时预留（防并发重复创建）
 *
 * <p>压测发现：同一账号 / 同一角色标识在并发提交下，
 * 应用层的“先查后写”存在 TOCTOU 竞态，会落多条重复数据。
 * 此处用 Redis SET NX 预留短 TTL 标记，并发第二个请求直接被拒，
 * 避免依赖未提交事务的快照。
 *
 * <p>Redis 不可用时自动降级（不阻塞业务），业务仍靠应用层查重。
 */
@Component
@Slf4j
public class BizUniqueGuard {

    private final RedisUtils redisUtils;

    public BizUniqueGuard(RedisUtils redisUtils) {
        this.redisUtils = redisUtils;
    }

    /**
     * 预留一个业务唯一键。
     *
     * @param scene           场景，如 user:create、role:create
     * @param key             唯一标识（如 tenantId:username）
     * @param ttlSeconds      预留有效期（秒）
     * @param conflictMessage 被并发占用时返回给前端的提示
     * @return 释放动作（业务失败时可调用以允许立即重试，成功路径交给 TTL 兜底）
     */
    public Runnable reserve(String scene, String key, long ttlSeconds, String conflictMessage) {
        final String lockKey = RedisKeys.bizLock(scene, key);
        boolean reserved = false;
        try {
            reserved = Boolean.TRUE.equals(redisUtils.setIfAbsent(lockKey, "1", ttlSeconds, TimeUnit.SECONDS));
        } catch (Exception e) {
            log.warn("业务唯一性预留失败（Redis 不可用，降级为应用层查重）: {}", e.getMessage());
            return () -> { };
        }
        if (!reserved) {
            throw new RateLimitException(Constants.CODE_429, conflictMessage);
        }
        return () -> {
            try {
                redisUtils.delete(lockKey);
            } catch (Exception ignore) {
                // 释放失败无需处理，TTL 会自行失效
            }
        };
    }
}
