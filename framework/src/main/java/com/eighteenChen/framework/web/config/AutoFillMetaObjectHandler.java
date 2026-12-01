package com.eighteenChen.framework.web.config;

import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.framework.security.context.SecurityUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.util.Date;

/**
 * MyBatis-Plus 自动填充处理器
 * 自动填充 createBy、createTime、updateBy、updateTime 字段
 * createBy/updateBy 存储用户ID（Long），无用户时填0L（系统）
 */
@Slf4j
@Component
public class AutoFillMetaObjectHandler implements MetaObjectHandler {

    private static final Long SYSTEM_USER_ID = 0L;
    private final TenantProperties tenantProperties;

    public AutoFillMetaObjectHandler(TenantProperties tenantProperties) {
        this.tenantProperties = tenantProperties;
    }

    @Override
    public void insertFill(MetaObject metaObject) {
        fillTenantId(metaObject);
        Long userId = getSafeUserId();
        this.strictInsertFill(metaObject, "createBy", Long.class, userId);
        this.strictInsertFill(metaObject, "createTime", Date.class, new Date());
        this.strictInsertFill(metaObject, "updateBy", Long.class, userId);
        this.strictInsertFill(metaObject, "updateTime", Date.class, new Date());
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        Long userId = getSafeUserId();
        this.strictUpdateFill(metaObject, "updateBy", Long.class, userId);
        this.strictUpdateFill(metaObject, "updateTime", Date.class, new Date());
    }

    private void fillTenantId(MetaObject metaObject) {
        // 显式跨租户操作不自动填充；普通写入即使关闭 SQL 隔离，也要保留默认租户归属。
        if (TenantUtils.isTenantIsolationIgnored()) {
            return;
        }
        Object entity = metaObject.getOriginalObject();
        TableName tableName = entity.getClass().getAnnotation(TableName.class);
        if (tableName == null || !tenantProperties.isTenantTable(tableName.value())) {
            return;
        }

        Long tenantId = TenantUtils.getTenantId();
        if (tenantId == null) {
            tenantId = tenantProperties.isEnabled()
                    ? TenantUtils.requireTenantId()
                    : tenantProperties.getDefaultTenantId();
        }
        if (tenantId != null) {
            this.strictInsertFill(metaObject, "tenantId", Long.class, tenantId);
        }
    }

    private Long getSafeUserId() {
        try {
            Long userId = SecurityUtils.getUserId();
            return userId != null ? userId : SYSTEM_USER_ID;
        } catch (Exception e) {
            return SYSTEM_USER_ID;
        }
    }
}
