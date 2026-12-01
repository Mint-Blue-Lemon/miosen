package com.eighteenChen.framework.mybatis.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/**
 * 租户隔离配置。
 */
@Data
@Component
@ConfigurationProperties(prefix = "miosen.tenant")
public class TenantProperties {

    /**
 * 是否在 MyBatis-Plus 拦截器链中启用租户 SQL 隔离。
     */
    private boolean enabled = false;

    /**
 * 租户业务表使用的租户字段。
     */
    private String column = "tenant_id";

    /**
 * 非租户部署创建的数据记录使用的租户值。
     */
    private Long defaultTenantId = 1L;

    /** 租户可分配的基础菜单，与基础版菜单种子保持一致。 */
    private Set<Integer> defaultMenuIds = new LinkedHashSet<>(Set.of(
            4, 54, 5, 201, 202, 203, 204, 205, 206, 207,
            6, 211, 212, 213, 214, 406, 101, 241, 242, 243, 244, 109, 321, 322, 323, 128, 271, 272
    ));

    /**
 * 显式白名单。混合范围表和平台全局表不能加入此列表。
     */
    private Set<String> tables = new LinkedHashSet<>(Set.of(
            "sys_dept",
            "sys_role",
            "sys_role_dept",
            "sys_role_menu",
            "sys_role_menu_time",
            "sys_tenant_invitation",
            "sys_user",
            "sys_user_dept",
            "sys_user_menu",
            "sys_user_role",
            "sys_user_social",
            "sys_file",
            "sys_upload_chunk"
    ));

    public boolean isTenantTable(String tableName) {
        String normalized = normalizeTableName(tableName);
        return normalized != null && tables.stream()
                .map(this::normalizeTableName)
                .anyMatch(normalized::equals);
    }

    private String normalizeTableName(String tableName) {
        if (tableName == null || tableName.isBlank()) {
            return null;
        }
        String normalized = tableName.replace("`", "").trim().toLowerCase(Locale.ROOT);
        int schemaSeparator = normalized.lastIndexOf('.');
        return schemaSeparator >= 0 ? normalized.substring(schemaSeparator + 1) : normalized;
    }
}
