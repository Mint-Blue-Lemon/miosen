package com.eighteenChen.framework.mybatis.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.parser.JsqlParserGlobal;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.baomidou.mybatisplus.extension.plugins.inner.DataPermissionInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.web.interceptor.FileRefInterceptor;
import lombok.extern.slf4j.Slf4j;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

@Configuration
@MapperScan("com.eighteenChen.mapper")
@Slf4j
public class MybatisPlusConfig {

    /** SQL 解析线程池最小线程数。 */
    private static final int SQL_PARSER_MIN_THREADS = 4;

    /** SQL 解析线程池最大线程数。 */
    private static final int SQL_PARSER_MAX_THREADS = 32;

    private static final AtomicInteger SQL_PARSER_SEQ = new AtomicInteger();

    private static volatile boolean sqlParserExecutorConfigured;

    private final TenantProperties tenantProperties;

    public MybatisPlusConfig(TenantProperties tenantProperties) {
        this.tenantProperties = tenantProperties;
        configureSqlParserExecutor();
    }

    /**
     * 替换 MyBatis-Plus 默认的 SQL 解析线程池。
     *
     * <p>默认池大小按可用 CPU 钳制在 1~2 个线程，而容器里通常只识别到 1 个 CPU。
     * 一旦某条 SQL 解析变慢或阻塞，唯一的工作线程被占满，后续所有 SQL 解析都会排队超时，
     * 表现为整站接口 503/假死。这里改为“无排队队列 + 可扩容 + 拒绝时调用方自己执行”的池，
     * 保证任何一条 SQL 解析都不会把整个服务拖死。</p>
     */
    private static synchronized void configureSqlParserExecutor() {
        if (sqlParserExecutorConfigured) {
            return;
        }
        int coreSize = Math.max(SQL_PARSER_MIN_THREADS,
                Math.min(SQL_PARSER_MAX_THREADS, Runtime.getRuntime().availableProcessors() * 2));
        ThreadPoolExecutor executor = new ThreadPoolExecutor(
                coreSize,
                SQL_PARSER_MAX_THREADS,
                60L,
                TimeUnit.SECONDS,
                new SynchronousQueue<>(),
                runnable -> {
                    Thread thread = new Thread(runnable,
                            "miosen-sql-parser-" + SQL_PARSER_SEQ.incrementAndGet());
                    thread.setDaemon(true);
                    return thread;
                },
                new ThreadPoolExecutor.CallerRunsPolicy());
        // 第二个参数为 true 时注册 JVM 关闭钩子，容器优雅停机不会残留线程。
        JsqlParserGlobal.setExecutorService(executor, true);
        sqlParserExecutorConfigured = true;
        log.info("SQL 解析线程池已初始化: core={}, max={}", coreSize, SQL_PARSER_MAX_THREADS);
    }

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor(FileRefInterceptor fileRefInterceptor,
                                                          DataScopeInterceptor dataScopeInterceptor) {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();

        // 保留拦截器实例，使刷新后的配置可以切换租户隔离，而不必重建整个 MyBatis 拦截器链。
        interceptor.addInnerInterceptor(tenantLineInnerInterceptor());
        log.info("租户隔离状态: {}, 配置表数量: {}",
                tenantProperties.isEnabled() ? "已开启" : "已关闭",
                tenantProperties.getTables().size());

        interceptor.addInnerInterceptor(fileRefInterceptor);
        interceptor.addInnerInterceptor(new DataPermissionInterceptor(dataScopeInterceptor));
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        return interceptor;
    }

    /**
     * 仅供统一的 MybatisPlusInterceptor 链创建租户拦截器。
     *
     * <p>不能声明为 Spring Bean。MyBatis-Plus 会自动收集所有
     * InnerInterceptor Bean；若同时手动加入链路，可能产生重复的 SQL
     * 解析和参数映射不一致。</p>
     */
    TenantLineInnerInterceptor tenantLineInnerInterceptor() {
        return new TenantLineInnerInterceptor(new TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                return new LongValue(TenantUtils.requireTenantId());
            }

            @Override
            public String getTenantIdColumn() {
                return tenantProperties.getColumn();
            }

            @Override
            public boolean ignoreTable(String tableName) {
                return !tenantProperties.isEnabled()
                        || TenantUtils.isTenantIsolationIgnored()
                        || !tenantProperties.isTenantTable(tableName);
            }
        });
    }
}