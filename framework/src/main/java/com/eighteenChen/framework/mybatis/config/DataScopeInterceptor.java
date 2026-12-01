package com.eighteenChen.framework.mybatis.config;

import com.baomidou.mybatisplus.extension.plugins.handler.MultiDataPermissionHandler;
import com.eighteenChen.LoginUser;
import com.eighteenChen.UserEntity.Role;
import com.eighteenChen.framework.security.context.SecurityUtils;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import net.sf.jsqlparser.expression.operators.relational.EqualsTo;
import net.sf.jsqlparser.expression.operators.relational.InExpression;
import net.sf.jsqlparser.expression.operators.relational.ParenthesedExpressionList;
import net.sf.jsqlparser.schema.Column;
import net.sf.jsqlparser.schema.Table;
import net.sf.jsqlparser.statement.select.ParenthesedSelect;
import net.sf.jsqlparser.statement.select.PlainSelect;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/**
 * 数据权限处理器。
 *
 * <p>数据权限只对明确声明过的组织数据表生效。不同表的组织字段不同：
 * 用户通过 sys_user_dept 关联部门，部门使用 id，其他带 dept_id 的组织数据表
 * 使用 dept_id。未知表不追加条件，避免把不存在的字段拼进 SQL。</p>
 *
 * <p>dataScope 取值：1=全部数据，2=自定义数据，3=本部门数据，
 * 4=本部门及以下数据，5=仅本人数据。</p>
 *
 * <p>重要：权限解析过程中读取部门/角色部门关系时，必须绕过 MyBatis 拦截器链
 * （直接走 JDBC）。若在这里调用 Mapper，SQL 会再次进入数据权限拦截器，
 * 形成“解析->查询->再解析”的无限递归，最终拖垮 SQL 解析线程池并让整个服务假死。</p>
 */
@Slf4j
@Component
public class DataScopeInterceptor implements MultiDataPermissionHandler, ApplicationContextAware {

    private static final Set<String> USER_SCOPE_TABLES = Set.of("sys_user");
    private static final Set<String> DEPT_SCOPE_TABLES = Set.of("sys_dept");
    /**
     * 这些表存在自增主键 id 列，拒绝条件用 id 表达；其余组织关联表没有 id，用 dept_id。
     */
    private static final Set<String> ID_COLUMN_TABLES = Set.of(
            "sys_user",
            "sys_dept",
            "sys_role",
            "sys_tenant_invitation"
    );

    private static final Set<String> DEPT_COLUMN_SCOPE_TABLES = Set.of(
            "sys_role",
            "sys_role_dept",
            "sys_user_dept",
            "sys_tenant_invitation"
    );

    /**
     * 部门子树查询：以 parent_id 为真实层级，path 只用于阻止脏数据形成环。
     */
    private static final String DESCENDANT_DEPT_SQL =
            "WITH RECURSIVE dept_tree AS ("
                    + " SELECT id, parent_id, CAST(id AS CHAR(2000)) AS path FROM sys_dept"
                    + " WHERE is_deleted = 0 AND id = ?"
                    + " UNION ALL"
                    + " SELECT child.id, child.parent_id, CONCAT(tree.path, ',', child.id)"
                    + " FROM sys_dept child INNER JOIN dept_tree tree ON child.parent_id = tree.id"
                    + " WHERE child.is_deleted = 0 AND FIND_IN_SET(child.id, tree.path) = 0"
                    + ") SELECT id FROM dept_tree ORDER BY id";

    /**
     * 角色自定义数据权限：角色 ID 全局唯一，按 role_id 过滤即已限定范围。
     */
    private static final String ROLE_DEPT_SQL =
            "SELECT dept_id FROM sys_role_dept WHERE role_id = ? AND is_deleted = 0";

    /**
     * 重入保护：解析自身绝不允许再触发一次解析。
     */
    private static final ThreadLocal<Boolean> RESOLVING = new ThreadLocal<>();

    private static final int QUERY_TIMEOUT_SECONDS = 5;

    private ApplicationContext applicationContext;

    private volatile DataSource dataSource;

    @Override
    public void setApplicationContext(ApplicationContext ctx) throws BeansException {
        this.applicationContext = ctx;
    }

    /**
     * 兼容非多表处理器调用；真正的查询会走下面带 Table 参数的方法。
     */
    @Override
    public Expression getSqlSegment(Expression whereExpression, String mappedStatementId) {
        // DataPermissionInterceptor 约定：null 表示不追加权限条件。
        // 不能返回原 WHERE 表达式，否则插件会将它再次拼接到原 SQL 上。
        return null;
    }

    @Override
    public Expression getSqlSegment(Table table, Expression whereExpression, String mappedStatementId) {
        String tableName = normalizeTableName(table);
        if (!isScopedTable(tableName)) {
            return null;
        }

        try {
            LoginUser loginUser = SecurityUtils.getSysUser();
            // 登录查询本身没有用户上下文，必须允许认证流程读取用户表。
            if (loginUser == null) {
                return null;
            }

            Integer dataScope = getDataScope(loginUser);
            if (dataScope == null || dataScope == 1) {
                return null;
            }

            Expression permission = buildPermission(table, tableName, dataScope, loginUser);
            // 受控表在权限信息缺失或配置异常时拒绝访问，不能通过返回空条件绕过过滤。
            return permission == null ? denyExpression(table, tableName) : permission;
        } catch (Exception e) {
            log.warn("数据权限处理异常，受控表拒绝访问，table={}, statementId={}, message={}",
                    tableName, mappedStatementId, e.getMessage());
            return denyExpression(table, tableName);
        }
    }

    private boolean isScopedTable(String tableName) {
        return USER_SCOPE_TABLES.contains(tableName)
                || DEPT_SCOPE_TABLES.contains(tableName)
                || DEPT_COLUMN_SCOPE_TABLES.contains(tableName);
    }

    private Expression buildPermission(Table table, String tableName, Integer dataScope, LoginUser loginUser) {
        if (USER_SCOPE_TABLES.contains(tableName)) {
            if (dataScope == 5) {
                Long selfId = loginUser.getId();
                if (selfId == null || selfId <= 0) {
                    return null;
                }
                return new EqualsTo(new Column(table, "id"), new LongValue(selfId));
            }
            Set<Long> deptIds = resolveDepartmentIds(dataScope, loginUser);
            return deptIds.isEmpty() ? null : buildUserDepartmentExpression(table, deptIds);
        }

        Set<Long> deptIds = resolveDepartmentIds(dataScope, loginUser);
        if (deptIds.isEmpty()) {
            return null;
        }
        String columnName = DEPT_SCOPE_TABLES.contains(tableName) ? "id" : "dept_id";
        return buildInExpression(table, columnName, deptIds);
    }

    /**
     * 用户表不能直接拼 dept_id，使用用户部门关联表筛选用户 ID。
     */
    private Expression buildUserDepartmentExpression(Table userTable, Set<Long> deptIds) {
        Table relationTable = new Table("sys_user_dept");
        PlainSelect relationQuery = new PlainSelect()
                .addSelectItem(new Column(relationTable, "user_id"))
                .withFromItem(relationTable)
                .withWhere(buildInExpression(relationTable, "dept_id", deptIds));
        ParenthesedSelect relationSelect = new ParenthesedSelect().withSelect(relationQuery);
        return new InExpression(new Column(userTable, "id"), relationSelect);
    }

    private Expression buildInExpression(Table table, String columnName, Collection<Long> values) {
        ParenthesedExpressionList<LongValue> expressionList = new ParenthesedExpressionList<>();
        values.stream()
                .filter(Objects::nonNull)
                .filter(value -> value > 0)
                .distinct()
                .sorted()
                .map(LongValue::new)
                .forEach(expressionList::addExpression);
        return new InExpression(new Column(table, columnName), expressionList);
    }

    /**
     * 拒绝访问条件。
     *
     * <p>不能用 {@code 1 = 0} 这样的常量假条件：Druid 开启 wall 过滤后会把
     * always-false 常量判定为 SQL 注入，直接抛 SQLException，导致数据权限受限的
     * 查询返回 500（正确行为应是查不到数据）。这里改成“范围列等于不可能的负数”，
     * 语义同样是查不到任何行，但不会被 WallFilter 拦截。</p>
     */
    private Expression denyExpression(Table table, String tableName) {
        String columnName = ID_COLUMN_TABLES.contains(tableName) ? "id" : "dept_id";
        return new EqualsTo(new Column(table, columnName), new LongValue(-1L));
    }

    private Integer getDataScope(LoginUser loginUser) {
        if (loginUser.getRoles() != null && !loginUser.getRoles().isEmpty()) {
            Integer scope = loginUser.getRoles().stream()
                    .filter(Objects::nonNull)
                    .map(Role::getDataScope)
                    .filter(Objects::nonNull)
                    .min(Integer::compareTo)
                    .orElse(null);
            if (scope != null) {
                return scope;
            }
        }
        // 网关只携带轻量身份时无法得知角色配置，默认按最小权限处理。
        return 5;
    }

    private Set<Long> resolveDepartmentIds(Integer dataScope, LoginUser loginUser) {
        Set<Long> currentDeptIds = normalizeIds(loginUser.getDeptIds());
        if (dataScope != 2 && (dataScope != 4 || currentDeptIds.isEmpty())) {
            return currentDeptIds;
        }
        // 解析过程中再次进入（例如解析自身被别的查询触发）时，只用当前部门，
        // 绝不二次发起查询，避免无限递归。
        if (Boolean.TRUE.equals(RESOLVING.get())) {
            log.warn("数据权限解析重入，已跳过部门扩展，dataScope={}", dataScope);
            return currentDeptIds;
        }
        RESOLVING.set(Boolean.TRUE);
        try {
            if (dataScope == 2) {
                return resolveCustomDepartmentIds(loginUser);
            }
            Set<Long> allDeptIds = new LinkedHashSet<>(currentDeptIds);
            for (Long deptId : currentDeptIds) {
                allDeptIds.addAll(queryLongs(DESCENDANT_DEPT_SQL, deptId));
            }
            return allDeptIds;
        } finally {
            RESOLVING.remove();
        }
    }

    private Set<Long> resolveCustomDepartmentIds(LoginUser loginUser) {
        if (loginUser.getRoles() == null || loginUser.getRoles().isEmpty()) {
            return Set.of();
        }
        Set<Long> allDeptIds = new LinkedHashSet<>();
        for (Role role : loginUser.getRoles()) {
            if (role == null || role.getId() == null) {
                continue;
            }
            allDeptIds.addAll(queryLongs(ROLE_DEPT_SQL, Long.valueOf(role.getId())));
        }
        return allDeptIds;
    }

    /**
     * 绕过 MyBatis 直接读取权限元数据，避免再次进入数据权限拦截器。
     */
    private List<Long> queryLongs(String sql, Long argument) {
        DataSource source = resolveDataSource();
        if (source == null) {
            log.warn("数据权限无法获取数据源，按当前部门范围处理，sql={}", sql);
            return List.of();
        }
        List<Long> result = new ArrayList<>();
        try (Connection connection = source.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setQueryTimeout(QUERY_TIMEOUT_SECONDS);
            if (argument != null) {
                statement.setLong(1, argument);
            }
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    long value = resultSet.getLong(1);
                    if (value > 0) {
                        result.add(value);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("数据权限元数据查询失败，sql={}，argument={}，message={}", sql, argument, e.getMessage());
        }
        return result;
    }

    private DataSource resolveDataSource() {
        DataSource current = this.dataSource;
        if (current != null) {
            return current;
        }
        synchronized (this) {
            if (this.dataSource == null && applicationContext != null) {
                try {
                    this.dataSource = applicationContext.getBean(DataSource.class);
                } catch (Exception e) {
                    log.warn("数据权限无法获取 DataSource：{}", e.getMessage());
                }
            }
            return this.dataSource;
        }
    }

    private Set<Long> normalizeIds(Object values) {
        if (!(values instanceof Collection<?> collection)) {
            return Set.of();
        }
        Set<Long> result = new LinkedHashSet<>();
        for (Object value : collection) {
            if (value instanceof Number number && number.longValue() > 0) {
                result.add(number.longValue());
            } else if (value instanceof String text) {
                try {
                    long parsed = Long.parseLong(text);
                    if (parsed > 0) {
                        result.add(parsed);
                    }
                } catch (NumberFormatException ignored) {
                    // 忽略无法转换的脏数据。
                }
            }
        }
        return result;
    }

    private Set<Long> normalizeIds(List<Long> values) {
        return normalizeIds((Object) values);
    }

    private String normalizeTableName(Table table) {
        if (table == null || table.getName() == null || table.getName().isBlank()) {
            return null;
        }
        String name = table.getName().replace("`", "").trim().toLowerCase(Locale.ROOT);
        int schemaSeparator = name.lastIndexOf('.');
        return schemaSeparator >= 0 ? name.substring(schemaSeparator + 1) : name;
    }
}