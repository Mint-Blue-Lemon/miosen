package com.eighteenChen.service;

import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.RedisUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.AfterEach;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MenuCacheInvalidatorTest {

    private RedisUtils redisUtils;
    private MenuCacheInvalidator invalidator;

    @BeforeEach
    void setUp() {
        redisUtils = mock(RedisUtils.class);
        invalidator = new MenuCacheInvalidator(redisUtils);
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void clearsAllMenuKeysAndAdvancesGlobalVersion() {
        Set<String> keys = Set.of(
                "system:cache:menu:tree",
                "system:cache:menu:role:ROLE_ADMIN",
                "system:cache:menu:version:ROLE_ADMIN");
        when(redisUtils.scanKeys("cache:menu:*")).thenReturn(keys);
        when(redisUtils.incrBy(RedisKeys.menuCacheVersion(), 1L)).thenReturn(8L);

        invalidator.invalidateAll();

        verify(redisUtils).deleteRawKeys(keys);
        verify(redisUtils).incrBy(RedisKeys.menuCacheVersion(), 1L);
    }

    @Test
    void legacyCacheWithoutGlobalVersionIsInvalidatedBeforeFirstUse() {
        when(redisUtils.get(RedisKeys.menuCacheVersion())).thenReturn(null, null, "1");
        when(redisUtils.scanKeys("cache:menu:*")).thenReturn(Set.of("system:cache:menu:tree"));
        when(redisUtils.incrBy(RedisKeys.menuCacheVersion(), 1L)).thenReturn(1L);

        assertThat(invalidator.ensureVersion()).isEqualTo(1L);

        verify(redisUtils).deleteRawKeys(Set.of("system:cache:menu:tree"));
        verify(redisUtils).incrBy(RedisKeys.menuCacheVersion(), 1L);
    }

    @Test
    void defersRoleInvalidationUntilTransactionCommits() {
        TransactionSynchronizationManager.initSynchronization();
        when(redisUtils.incrBy(RedisKeys.roleMenuVersion("ROLE_ADMIN"), 1L)).thenReturn(2L);
        when(redisUtils.incrBy(RedisKeys.menuCacheVersion(), 1L)).thenReturn(3L);

        invalidator.invalidateRoleMenusAfterCommit("ROLE_ADMIN");

        verify(redisUtils, never()).delete(RedisKeys.roleMenus("ROLE_ADMIN"));
        for (TransactionSynchronization synchronization : TransactionSynchronizationManager.getSynchronizations()) {
            synchronization.afterCommit();
        }
        verify(redisUtils).delete(RedisKeys.roleMenus("ROLE_ADMIN"));
        verify(redisUtils).incrBy(RedisKeys.roleMenuVersion("ROLE_ADMIN"), 1L);
        verify(redisUtils).incrBy(RedisKeys.menuCacheVersion(), 1L);
    }
}
