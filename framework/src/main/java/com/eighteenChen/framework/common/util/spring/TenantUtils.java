package com.eighteenChen.framework.common.util.spring;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * 租户工具类
 * 用于在请求上下文中设置和获取当前租户ID
 */
public class TenantUtils {

    private static final ThreadLocal<Long> TENANT_ID = new ThreadLocal<>();
    private static final ThreadLocal<Integer> IGNORE_TENANT_DEPTH =
            ThreadLocal.withInitial(() -> 0);

    private TenantUtils() {
    }

    public static void setTenantId(Long tenantId) {
        if (tenantId == null) {
            TENANT_ID.remove();
            return;
        }
        if (tenantId <= 0) {
            throw new IllegalArgumentException("Tenant id must be greater than zero");
        }
        TENANT_ID.set(tenantId);
    }

    public static Long getTenantId() {
        return TENANT_ID.get();
    }

    public static Long requireTenantId() {
        Long tenantId = getTenantId();
        if (tenantId == null || tenantId <= 0) {
            throw new IllegalStateException(
                    "Tenant isolation is enabled, but no valid tenant id exists in the current context");
        }
        return tenantId;
    }

    public static boolean isTenantIsolationIgnored() {
        return IGNORE_TENANT_DEPTH.get() > 0;
    }

    public static TenantContextSnapshot captureContext() {
        return new TenantContextSnapshot(TENANT_ID.get(), IGNORE_TENANT_DEPTH.get());
    }

    public static void runWithTenantId(Long tenantId, Runnable action) {
        withTenantId(tenantId, () -> {
            action.run();
            return null;
        });
    }

    public static <T> T withTenantId(Long tenantId, Supplier<T> action) {
        Objects.requireNonNull(action, "action");
        Long previousTenantId = TENANT_ID.get();
        try {
            setTenantId(tenantId);
            return action.get();
        } finally {
            setTenantId(previousTenantId);
        }
    }

    public static void runWithContext(TenantContextSnapshot snapshot, Runnable action) {
        withContext(snapshot, () -> {
            action.run();
            return null;
        });
    }

    public static <T> T withContext(TenantContextSnapshot snapshot, Supplier<T> action) {
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(action, "action");
        TenantContextSnapshot previousContext = captureContext();
        try {
            restoreContext(snapshot);
            return action.get();
        } finally {
            restoreContext(previousContext);
        }
    }

    public static void runWithoutTenantIsolation(Runnable action) {
        withoutTenantIsolation(() -> {
            action.run();
            return null;
        });
    }

    public static <T> T withoutTenantIsolation(Supplier<T> action) {
        Objects.requireNonNull(action, "action");
        IGNORE_TENANT_DEPTH.set(IGNORE_TENANT_DEPTH.get() + 1);
        try {
            return action.get();
        } finally {
            int remainingDepth = IGNORE_TENANT_DEPTH.get() - 1;
            if (remainingDepth <= 0) {
                IGNORE_TENANT_DEPTH.remove();
            } else {
                IGNORE_TENANT_DEPTH.set(remainingDepth);
            }
        }
    }

    public static void clear() {
        TENANT_ID.remove();
        IGNORE_TENANT_DEPTH.remove();
    }

    private static void restoreContext(TenantContextSnapshot snapshot) {
        clear();
        setTenantId(snapshot.tenantId());
        if (snapshot.ignoreTenantDepth() > 0) {
            IGNORE_TENANT_DEPTH.set(snapshot.ignoreTenantDepth());
        }
    }

    public record TenantContextSnapshot(Long tenantId, int ignoreTenantDepth) {
        public TenantContextSnapshot {
            if (tenantId != null && tenantId <= 0) {
                throw new IllegalArgumentException("Tenant id must be greater than zero");
            }
            if (ignoreTenantDepth < 0) {
                throw new IllegalArgumentException("Tenant ignore depth must not be negative");
            }
        }
    }
}
