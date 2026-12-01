package com.eighteenChen.framework.common.util.spring;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TenantContextTest {

    @AfterEach
    void clearTenantContext() {
        TenantUtils.clear();
        SecurityContextHolder.clearContext();
    }

    @Test
    void scopedTenantRestoresPreviousContext() {
        TenantUtils.setTenantId(10L);

        Long nestedValue = TenantUtils.withTenantId(20L, TenantUtils::getTenantId);

        assertEquals(20L, nestedValue);
        assertEquals(10L, TenantUtils.getTenantId());
    }

    @Test
    void nestedBypassRestoresDepth() {
        assertFalse(TenantUtils.isTenantIsolationIgnored());

        TenantUtils.runWithoutTenantIsolation(() -> {
            assertTrue(TenantUtils.isTenantIsolationIgnored());
            TenantUtils.runWithoutTenantIsolation(() ->
                    assertTrue(TenantUtils.isTenantIsolationIgnored()));
            assertTrue(TenantUtils.isTenantIsolationIgnored());
        });

        assertFalse(TenantUtils.isTenantIsolationIgnored());
    }

    @Test
    void snapshotRestoresTenantAndBypassState() {
        TenantUtils.setTenantId(15L);
        AtomicReference<TenantUtils.TenantContextSnapshot> snapshot = new AtomicReference<>();
        TenantUtils.runWithoutTenantIsolation(() ->
                snapshot.set(TenantUtils.captureContext()));
        TenantUtils.clear();

        TenantUtils.runWithContext(snapshot.get(), () -> {
            assertEquals(15L, TenantUtils.getTenantId());
            assertTrue(TenantUtils.isTenantIsolationIgnored());
        });

        assertNull(TenantUtils.getTenantId());
        assertFalse(TenantUtils.isTenantIsolationIgnored());
    }

    @Test
    void taskDecoratorPropagatesAndRestoresWorkerContext() throws Exception {
        TenantContextTaskDecorator decorator = new TenantContextTaskDecorator();
        AtomicReference<Runnable> decoratedTask = new AtomicReference<>();
        TenantUtils.setTenantId(21L);
        TenantUtils.runWithoutTenantIsolation(() ->
                decoratedTask.set(decorator.decorate(() -> {
                    assertEquals(21L, TenantUtils.getTenantId());
                    assertTrue(TenantUtils.isTenantIsolationIgnored());
                })));
        TenantUtils.clear();

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            executor.submit(() -> TenantUtils.setTenantId(99L)).get();
            executor.submit(decoratedTask.get()).get();

            TenantUtils.TenantContextSnapshot workerContext =
                    executor.submit(TenantUtils::captureContext).get();
            assertEquals(99L, workerContext.tenantId());
            assertEquals(0, workerContext.ignoreTenantDepth());
        } finally {
            executor.submit(TenantUtils::clear).get();
            executor.shutdownNow();
        }
    }

    @Test
    void taskDecoratorPropagatesAndRestoresSecurityContext() throws Exception {
        TenantContextTaskDecorator decorator = new TenantContextTaskDecorator();
        Authentication caller = UsernamePasswordAuthenticationToken.authenticated(
                "caller", null, java.util.List.of());
        SecurityContextHolder.getContext().setAuthentication(caller);
        Runnable decorated = decorator.decorate(() ->
                assertEquals("caller", SecurityContextHolder.getContext().getAuthentication().getName()));
        SecurityContextHolder.clearContext();

        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Authentication worker = UsernamePasswordAuthenticationToken.authenticated(
                    "worker", null, java.util.List.of());
            executor.submit(() -> SecurityContextHolder.getContext().setAuthentication(worker)).get();
            executor.submit(decorated).get();

            String restoredName = executor.submit(() ->
                    SecurityContextHolder.getContext().getAuthentication().getName()).get();
            assertEquals("worker", restoredName);
        } finally {
            executor.submit(SecurityContextHolder::clearContext).get();
            executor.shutdownNow();
        }
    }
}
