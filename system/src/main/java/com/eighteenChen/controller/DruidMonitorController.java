package com.eighteenChen.controller;

import com.alibaba.druid.stat.DruidStatManagerFacade;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 数据库监控（Druid 连接池 / SQL 统计）。
 *
 * 说明：Druid 自带的 StatViewServlet 依赖 iframe + 会话登录，
 * 网关模式下（请求需要 JWT）无法在 iframe 中复用登录态，
 * 因此改为后端聚合接口 + 前端原生页面渲染。
 */
@Tag(name = "数据库监控")
@RestController
@RequestMapping("/monitor/druid")
public class DruidMonitorController {

    /** 数据源统计中允许下发的字段（白名单，避免泄露账号密码等敏感信息）。 */
    private static final String[] DATA_SOURCE_FIELDS = {
            "Identity", "Name", "DbType", "DriverClassName", "URL",
            "FilterClassNames", "WaitThreadCount", "NotEmptyWaitCount", "NotEmptyWaitMillis",
            "PoolingCount", "PoolingPeak", "ActiveCount", "ActivePeak", "ActivePeakTime",
            "ExecuteCount", "ErrorCount", "CommitCount", "RollbackCount",
            "PSCacheHitCount", "PSCacheMissCount",
            "StartTransactionCount", "TransactionQueryCount",
            "LogicConnectCount", "LogicCloseCount", "LogicConnectErrorCount",
            "PhysicalConnectCount", "PhysicalCloseCount", "PhysicalConnectErrorCount",
            "CreateCount", "CreateErrorCount", "CreateTimespanMillis", "DestroyCount",
            "MaxActive", "InitialSize", "MinIdle", "MaxWait", "QueryTimeout",
            "TransactionIsolation", "TestOnBorrow", "TestWhileIdle", "TimeBetweenEvictionRunsMillis",
            "MinEvictableIdleTimeMillis", "MaxEvictableIdleTimeMillis",
            "ConnectionThreadCount", "TransactionThresholdMillis"
    };

    private static final String[] SQL_COUNT_FIELDS = {
            "ExecuteCount", "ErrorCount", "TotalTime", "MaxTimespan", "EffectedRowCount",
            "UpdateCount", "FetchRowCount", "ConcurrentMax", "RunningCount",
            "InTransactionCount", "ResultSetHoldTime", "ExecuteAndResultSetHoldTime",
            "LastTime", "LastErrorTime"
    };

    @Operation(summary = "获取数据库连接池与 SQL 监控数据")
    @GetMapping
    public Result overview(@RequestParam(required = false) String keyword,
                           @RequestParam(required = false, defaultValue = "executeCount") String sort,
                           @RequestParam(required = false, defaultValue = "200") Integer limit) {
        DruidStatManagerFacade facade = DruidStatManagerFacade.getInstance();

        List<Map<String, Object>> dataSources = new ArrayList<>();
        List<Map<String, Object>> sqlStats = new ArrayList<>();

        try {
            List<Map<String, Object>> raw = facade.getDataSourceStatDataList();
            if (raw != null) {
                for (Map<String, Object> item : raw) {
                    dataSources.add(normalizeDataSource(item));
                    Object identity = item.get("Identity");
                    if (identity == null) {
                        identity = item.get("identity");
                    }
                    collectSqlStat(facade, identity, String.valueOf(item.getOrDefault("Name", "")), sqlStats);
                }
            }
        } catch (Exception e) {
            dataSources.clear();
        }

        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);
        if (!kw.isEmpty()) {
            List<Map<String, Object>> filtered = new ArrayList<>();
            for (Map<String, Object> item : sqlStats) {
                String sql = String.valueOf(item.get("sql"));
                String name = String.valueOf(item.get("name"));
                if (sql.toLowerCase(Locale.ROOT).contains(kw) || name.toLowerCase(Locale.ROOT).contains(kw)) {
                    filtered.add(item);
                }
            }
            sqlStats = filtered;
        }

        Comparator<Map<String, Object>> comparator = comparatorOf(sort);
        sqlStats.sort(comparator);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("dataSources", dataSources);
        result.put("sqlTotal", sqlStats.size());
        int max = limit == null || limit <= 0 ? 200 : Math.min(limit, 1000);
        result.put("sqlList", sqlStats.size() > max ? new ArrayList<>(sqlStats.subList(0, max)) : sqlStats);
        result.put("generatedAt", new Date());
        return Result.success(result);
    }

    @Operation(summary = "重置数据库监控统计")
    @OperationLog(title = "重置数据库监控统计", businessType = "CLEAN")
    @PostMapping("/reset")
    public Result reset() {
        DruidStatManagerFacade.getInstance().resetAll();
        return Result.success();
    }

    private void collectSqlStat(DruidStatManagerFacade facade, Object identity, String dataSourceName,
                                List<Map<String, Object>> target) {
        if (identity == null) {
            return;
        }
        if (!(identity instanceof Number)) {
            return;
        }
        try {
            List<Map<String, Object>> list = facade.getSqlStatDataList(((Number) identity).intValue());
            if (list == null) {
                return;
            }
            for (Map<String, Object> item : list) {
                Map<String, Object> normalized = normalizeSqlStat(item);
                normalized.put("dataSourceName", dataSourceName);
                target.add(normalized);
            }
        } catch (Exception ignored) {
            // 单个数据源统计异常不影响其他数据源
        }
    }

    private Comparator<Map<String, Object>> comparatorOf(String sort) {
        String key = sort == null ? "executeCount" : sort.trim();
        return (a, b) -> {
            Object left = a.get(key);
            Object right = b.get(key);
            if (left instanceof Number ln && right instanceof Number rn) {
                return Double.compare(rn.doubleValue(), ln.doubleValue());
            }
            String ls = String.valueOf(left).toLowerCase(Locale.ROOT);
            String rs = String.valueOf(right).toLowerCase(Locale.ROOT);
            return rs.compareTo(ls);
        };
    }

    private Map<String, Object> normalizeDataSource(Map<String, Object> raw) {
        Map<String, Object> data = new LinkedHashMap<>();
        for (String field : DATA_SOURCE_FIELDS) {
            Object value = readField(raw, field, Character.toLowerCase(field.charAt(0)) + field.substring(1));
            if (value == null) {
                continue;
            }
            String key = Character.toLowerCase(field.charAt(0)) + field.substring(1);
            if ("url".equals(key)) {
                value = maskUrl(String.valueOf(value));
            }
            data.put(key, value);
        }
        long active = asLong(data.get("activeCount"));
        long maxActive = asLong(data.get("maxActive"));
        long waiting = asLong(data.get("waitThreadCount"));
        String health;
        if (waiting > 0 || (maxActive > 0 && active >= maxActive)) {
            health = "WARN";
        } else {
            health = "OK";
        }
        data.put("healthStatus", health);
        data.put("activeRatio", maxActive > 0 ? Math.round(active * 100d / maxActive) : 0);
        return data;
    }

    private Map<String, Object> normalizeSqlStat(Map<String, Object> raw) {
        Map<String, Object> data = new LinkedHashMap<>();
        Object sql = raw.get("SQL");
        if (sql == null) {
            sql = raw.get("sql");
        }
        data.put("sql", sql == null ? "-" : String.valueOf(sql));
        Object name = raw.get("Name");
        if (name == null) {
            name = raw.get("name");
        }
        data.put("name", name == null ? "-" : String.valueOf(name));
        for (String field : SQL_COUNT_FIELDS) {
            Object value = readField(raw, field, Character.toLowerCase(field.charAt(0)) + field.substring(1));
            if (value != null) {
                data.put(Character.toLowerCase(field.charAt(0)) + field.substring(1), value);
            }
        }
        long executeCount = asLong(data.get("executeCount"));
        long totalTime = asLong(data.get("totalTime"));
        data.put("avgTime", executeCount > 0 ? Math.round(totalTime * 1d / executeCount) : 0);
        Object lastError = raw.get("LastErrorMessage");
        if (lastError != null && !String.valueOf(lastError).isEmpty()) {
            data.put("lastErrorMessage", String.valueOf(lastError));
        }
        return data;
    }

    private Object readField(Map<String, Object> raw, String primary, String fallback) {
        Object value = raw.get(primary);
        if (value == null) {
            value = raw.get(fallback);
        }
        return value;
    }

    private String maskUrl(String url) {
        if (url == null) {
            return "";
        }
        return url.replaceAll("(?i)(password=)[^&;]*", "$1******")
                .replaceAll("(?i)(user=)[^&;]*", "$1******");
    }

    private long asLong(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value == null) {
            return 0L;
        }
        try {
            return Long.parseLong(String.valueOf(value).trim());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }
}
