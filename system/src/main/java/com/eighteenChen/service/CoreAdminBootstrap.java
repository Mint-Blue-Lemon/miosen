package com.eighteenChen.service;

import com.eighteenChen.framework.common.util.UsernameBloomFilter;
import com.eighteenChen.framework.common.util.crypto.PasswordHelper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;

/** 首次安装时建立平台管理员；后续启动绝不覆盖已登记的账号。 */
@Slf4j
@Component
public class CoreAdminBootstrap implements ApplicationRunner {
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;
    private final UsernameBloomFilter bloomFilter;
    private final String password;

    public CoreAdminBootstrap(JdbcTemplate jdbc, TransactionTemplate transaction, UsernameBloomFilter bloomFilter,
                              @Value("${miosen.bootstrap.admin-password:}") String password) {
        this.jdbc = jdbc;
        this.transaction = transaction;
        this.bloomFilter = bloomFilter;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        boolean created = Boolean.TRUE.equals(transaction.execute(status -> {
            Integer roleId = jdbc.queryForObject(
                    "SELECT id FROM sys_role WHERE id = 1 AND flag = 'ROLE_ADMIN' FOR UPDATE", Integer.class);
            Long users = jdbc.queryForObject("SELECT COUNT(*) FROM sys_user", Long.class);
            if (users != null && users > 0) {
                return false;
            }
            int byteLength = password.getBytes(StandardCharsets.UTF_8).length;
            if (password.isBlank() || byteLength < 12 || byteLength > 72 || !password.equals(password.trim())) {
                throw new IllegalStateException("Set CORE_ADMIN_PASSWORD to 12-72 UTF-8 bytes, without surrounding spaces, for the first start");
            }
            jdbc.update("""
                    INSERT INTO sys_user (username, password, nickname, role, is_register, tenant_id, create_time)
                    VALUES ('admin', ?, '平台管理员', 'ROLE_ADMIN', '1', 1, CURRENT_TIMESTAMP)
                    """, PasswordHelper.hashPassword(password));
            Long userId = jdbc.queryForObject("SELECT id FROM sys_user WHERE username = 'admin' AND tenant_id = 1", Long.class);
            jdbc.update("INSERT INTO sys_user_role (user_id, role_id, tenant_id) VALUES (?, ?, 1)", userId, roleId);
            jdbc.update("INSERT INTO sys_user_dept (user_id, dept_id, tenant_id) VALUES (?, 1, 1)", userId);
            jdbc.update("UPDATE sys_tenant SET owner_user_id = ? WHERE id = 1", userId);
            return true;
        }));
        if (created) {
            bloomFilter.put("admin");
            log.info("基础版首位管理员已初始化");
        }
    }
}
