package com.eighteenChen.framework.mybatis.config;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.toolkit.PluginUtils;
import com.baomidou.mybatisplus.extension.plugins.inner.DataPermissionInterceptor;
import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.security.token.JwtAuthenticationToken;
import org.apache.ibatis.builder.StaticSqlSource;
import org.apache.ibatis.mapping.BoundSql;
import org.apache.ibatis.mapping.MappedStatement;
import org.apache.ibatis.mapping.ParameterMapping;
import org.apache.ibatis.mapping.SqlCommandType;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;

import java.sql.SQLException;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DataScopeInterceptorTest {

    @AfterEach
    void clearSecurityContext() {
        SecurityUtils.clearUser();
    }

    @Test
    void administratorRoleNameDoesNotBypassUserScopeWithoutAllDataScope() {
        // 角色名不再作为数据权限旁路：只有角色 dataScope=1 才能访问全部数据。
        LoginUser loginUser = new LoginUser();
        loginUser.setId(1L);
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(1L, "ROLE_ADMIN", "ROLE_ADMIN", loginUser));

        Expression where = new EqualsTo(new Column("is_deleted"), new LongValue(0));
        Expression actual = new DataScopeInterceptor().getSqlSegment(new Table("sys_user"), where, "test");

        assertTrue(actual.toString().contains("id = 1"));
    }

    @Test
    void unscopedTableDoesNotDuplicateExistingWhereClause() throws SQLException {
        MybatisConfiguration configuration = new MybatisConfiguration();
        String sql = "SELECT * FROM sys_notify_delivery WHERE is_deleted = 0 AND status IN (?, ?)";
        List<ParameterMapping> mappings = List.of(
                new ParameterMapping.Builder(configuration, "firstStatus", String.class).build(),
                new ParameterMapping.Builder(configuration, "secondStatus", String.class).build());
        MappedStatement statement = new MappedStatement.Builder(configuration,
                "com.eighteenChen.mapper.NotifyDeliveryMapper.selectList",
                new StaticSqlSource(configuration, sql, mappings), SqlCommandType.SELECT).build();
        BoundSql boundSql = statement.getBoundSql(Map.of(
                "firstStatus", "RUNNING", "secondStatus", "CANCEL_REQUESTED"));

        new DataPermissionInterceptor(new DataScopeInterceptor())
                .beforeQuery(null, statement, boundSql.getParameterObject(), null, null, boundSql);

        String rewritten = PluginUtils.mpBoundSql(boundSql).sql();
        assertEquals(sql, rewritten);
        assertEquals(2, boundSql.getParameterMappings().size());
    }

    @Test
    void nonAdministratorStillReceivesOwnUserFilter() {
        LoginUser loginUser = new LoginUser();
        loginUser.setId(7L);
        loginUser.setRole("ROLE_USER");
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(7L, "ROLE_USER", "ROLE_USER", loginUser));

        Expression actual = new DataScopeInterceptor().getSqlSegment(new Table("sys_user"), null, "test");

        assertTrue(actual.toString().contains("id = 7"));
    }
}
