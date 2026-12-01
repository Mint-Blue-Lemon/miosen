package com.eighteenChen.service;

import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.RedisUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Set;

/**
 * 统一维护系统菜单缓存的失效和版本推进。
 *
 * <p>菜单数据可能由 Liquibase 直接写入数据库，不能只依赖菜单管理接口清缓存。
 * 应用启动完成后主动清理一次，并通过全局版本让已经登录的用户懒刷新菜单。</p>
 */
@Component
@Slf4j
public class MenuCacheInvalidator {

    private static final String MENU_CACHE_PATTERN = "cache:menu:*";
    private static final String TENANT_EFFECTIVE_MENU_CACHE_PATTERN_TEMPLATE = "cache:menu:effective:*:tenant:%d";

    private final RedisUtils redisUtils;

    public MenuCacheInvalidator(RedisUtils redisUtils) {
        this.redisUtils = redisUtils;
    }

    /**
     * Liquibase 通常在应用启动阶段完成，应用就绪后清理旧菜单缓存。
     * 清理失败不能阻止服务启动，但会留下明确日志供运维处理。
     */
    @EventListener(ApplicationReadyEvent.class)
    public void invalidateAfterApplicationReady() {
        try {
            invalidateAll();
        } catch (Exception e) {
            log.error("应用启动后清理菜单缓存失败，菜单可能需要等待缓存过期或手工刷新", e);
        }
    }

    /** 清理菜单树、角色菜单和菜单版本键，并推进全局版本。 */
    public void invalidateAll() {
        Set<String> keys = redisUtils.scanKeys(MENU_CACHE_PATTERN);
        if (keys != null && !keys.isEmpty()) {
            // scanKeys() 返回的是带服务前缀的完整键，必须使用 raw 删除方法。
            redisUtils.deleteRawKeys(keys);
        }
        Long version = redisUtils.incrBy(RedisKeys.menuCacheVersion(), 1L);
        log.info("菜单缓存已失效，全局菜单缓存版本={}", version);
    }

    /** 在当前事务提交后清理全部菜单缓存；没有事务时立即执行。 */
    public void invalidateAllAfterCommit() {
        afterCommit(this::invalidateAll);
    }

    /** 仅失效指定角色的菜单缓存，同时通知登录用户刷新。 */
    public void invalidateRoleMenus(String roleFlag) {
        if (roleFlag == null || roleFlag.isBlank()) {
            return;
        }
        redisUtils.delete(RedisKeys.roleMenus(roleFlag));
        redisUtils.incrBy(RedisKeys.roleMenuVersion(roleFlag), 1L);
        redisUtils.incrBy(RedisKeys.menuCacheVersion(), 1L);
    }

    /** 仅失效指定租户角色的菜单缓存。 */
    public void invalidateRoleMenus(Long tenantId, Long roleId) {
        if (roleId == null) {
            return;
        }
        redisUtils.delete(RedisKeys.roleMenus(tenantId, roleId));
        redisUtils.incrBy(RedisKeys.roleMenuVersion(tenantId, roleId), 1L);
        redisUtils.incrBy(RedisKeys.menuCacheVersion(), 1L);
    }

    /** 仅失效指定租户的有效菜单缓存。 */
    public void invalidateTenantEffectiveMenus(Long tenantId) {
        if (tenantId == null || tenantId <= 0) {
            return;
        }
        Set<String> keys = redisUtils.scanKeys(
                String.format(TENANT_EFFECTIVE_MENU_CACHE_PATTERN_TEMPLATE, tenantId));
        if (keys != null && !keys.isEmpty()) {
            redisUtils.deleteRawKeys(keys);
        }
    }

    /** 在事务提交后失效指定租户的有效菜单缓存。 */
    public void invalidateTenantEffectiveMenusAfterCommit(Long tenantId) {
        if (tenantId == null || tenantId <= 0) {
            return;
        }
        afterCommit(() -> invalidateTenantEffectiveMenus(tenantId));
    }

    /** 在当前事务提交后清理指定角色的菜单缓存。 */
    public void invalidateRoleMenusAfterCommit(String roleFlag) {
        if (roleFlag == null || roleFlag.isBlank()) {
            return;
        }
        afterCommit(() -> invalidateRoleMenus(roleFlag));
    }

    /** 在事务提交后失效指定租户角色菜单缓存。 */
    public void invalidateRoleMenusAfterCommit(Long tenantId, Long roleId) {
        if (roleId == null) {
            return;
        }
        afterCommit(() -> invalidateRoleMenus(tenantId, roleId));
    }

    private void afterCommit(Runnable action) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                try {
                    action.run();
                } catch (Exception e) {
                    log.error("事务提交后清理菜单缓存失败", e);
                }
            }
        });
    }

    /**
     * 返回当前全局版本。返回 null 表示旧部署尚未建立版本键。
     */
    public Long currentVersion() {
        String value = redisUtils.get(RedisKeys.menuCacheVersion());
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            log.warn("菜单全局版本键格式无效，将重新建立版本：{}", value);
            return null;
        }
    }

    /**
     * 确保旧环境存在全局版本。发现版本键缺失时先清理一次旧缓存，避免升级后继续使用旧菜单树。
     */
    public long ensureVersion() {
        Long current = currentVersion();
        if (current != null) {
            return current;
        }
        synchronized (this) {
            current = currentVersion();
            if (current == null) {
                invalidateAll();
                current = currentVersion();
            }
        }
        return current != null ? current : 0L;
    }
}
