package com.eighteenChen.framework.mybatis.config;

import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.toolkit.PluginUtils;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.web.interceptor.FileRefInterceptor;
import org.apache.ibatis.builder.StaticSqlSource;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.SqlCommandType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MybatisPlusTenantConfigTest {

    @AfterEach
    void clearTenantContext() {
        TenantUtils.clear();
    }

    @Test
    void tenantInterceptorRemainsInstalledWhenIsolationIsDisabled() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(false);

        MybatisPlusInterceptor interceptor = createConfig(properties).mybatisPlusInterceptor(
                new FileRefInterceptor(), new DataScopeInterceptor());

        assertTrue(interceptor.getInterceptors().stream()
                .anyMatch(TenantLineInnerInterceptor.class::isInstance));
    }

    @Test
    void tenantInterceptorIsPresentWhenIsolationIsEnabled() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);

        MybatisPlusInterceptor interceptor = createConfig(properties).mybatisPlusInterceptor(
                new FileRefInterceptor(), new DataScopeInterceptor());

        assertTrue(interceptor.getInterceptors().stream()
                .anyMatch(TenantLineInnerInterceptor.class::isInstance));
    }

    @Test
    void tenantHandlerUsesAllowlistAndFailsClosedWithoutContext() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        TenantLineHandler handler = createConfig(properties)
                .tenantLineInnerInterceptor()
                .getTenantLineHandler();

        assertFalse(handler.ignoreTable("sys_user"));
        assertFalse(handler.ignoreTable("`miosen_core`.`sys_dept`"));
        assertFalse(handler.ignoreTable("sys_role"));
        assertFalse(handler.ignoreTable("sys_role_menu"));
        assertFalse(handler.ignoreTable("sys_user_role"));
        assertFalse(handler.ignoreTable("sys_user_social"));
        assertTrue(handler.ignoreTable("sys_tenant"));
        assertTrue(handler.ignoreTable("sys_menu"));
        assertTrue(handler.ignoreTable("sys_user_notification"));
        assertTrue(handler.ignoreTable("sys_notify_config"));
        assertTrue(handler.ignoreTable("sys_notify_config_var"));
        assertTrue(handler.ignoreTable("sys_notify_channel_template"));
        assertTrue(handler.ignoreTable("sys_notify_delivery"));
        assertTrue(handler.ignoreTable("sys_notify_channel_account"));
        assertFalse(handler.ignoreTable("sys_file"));

        TenantUtils.setTenantId(42L);
        assertEquals("42", handler.getTenantId().toString());

        TenantUtils.clear();
        assertThrows(IllegalStateException.class, handler::getTenantId);
    }

    @Test
    void explicitTenantBypassOverridesAllowlist() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        TenantLineHandler handler = createConfig(properties)
                .tenantLineInnerInterceptor()
                .getTenantLineHandler();

        TenantUtils.runWithoutTenantIsolation(() ->
                assertTrue(handler.ignoreTable("sys_user")));
        assertFalse(handler.ignoreTable("sys_user"));
    }

    @Test
    void refreshedTenantSwitchChangesIsolationWithoutRebuildingInterceptor() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(false);
        TenantLineHandler handler = createConfig(properties)
                .tenantLineInnerInterceptor()
                .getTenantLineHandler();

        assertTrue(handler.ignoreTable("sys_user"));

        properties.setEnabled(true);
        assertFalse(handler.ignoreTable("sys_user"));

        properties.setEnabled(false);
        assertTrue(handler.ignoreTable("sys_user"));
    }

    @Test
    void tenantInterceptorAddsTenantPredicatesToBothTablesInUserRoleJoin() throws Exception {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        TenantUtils.setTenantId(42L);
        TenantLineInnerInterceptor interceptor = createConfig(properties).tenantLineInnerInterceptor();
        MybatisConfiguration configuration = new MybatisConfiguration();
        String sql = "SELECT r.* FROM sys_user_role ur "
                + "INNER JOIN sys_role r ON r.id = ur.role_id "
                + "WHERE r.is_deleted = 0 AND ur.user_id IN (?) ORDER BY r.id DESC LIMIT ?";
        MappedStatement statement = new MappedStatement.Builder(configuration,
                "com.eighteenChen.mapper.UserRoleMapper.selectRolesForUsers",
                new StaticSqlSource(configuration, sql), SqlCommandType.SELECT).build();
        BoundSql boundSql = statement.getBoundSql(Map.of("userIds", List.of(10L), "limit", 50));

        interceptor.beforeQuery(null, statement, boundSql.getParameterObject(), null, null, boundSql);

        String rewritten = PluginUtils.mpBoundSql(boundSql).sql().toLowerCase();
        assertTrue(rewritten.contains("ur.tenant_id = 42"), rewritten);
        assertTrue(rewritten.contains("r.tenant_id = 42"), rewritten);
    }

    private MybatisPlusConfig createConfig(TenantProperties properties) {
        return new MybatisPlusConfig(properties);
    }
}
