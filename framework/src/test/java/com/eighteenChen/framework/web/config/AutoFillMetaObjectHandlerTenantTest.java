package com.eighteenChen.framework.web.config;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.eighteenChen.MessagingEntity.NotifyDelivery;
import com.eighteenChen.UserEntity.Tenant;
import com.eighteenChen.UserEntity.User;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AutoFillMetaObjectHandlerTenantTest {

    @BeforeAll
    static void initializeTableMetadata() {
        initializeTableMetadata(User.class);
        initializeTableMetadata(Tenant.class);
        initializeTableMetadata(NotifyDelivery.class);
    }

    @AfterEach
    void clearTenantContext() {
        TenantUtils.clear();
    }

    @Test
    void disabledIsolationUsesDefaultTenant() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(false);
        properties.setDefaultTenantId(7L);
        User user = new User();

        new AutoFillMetaObjectHandler(properties)
                .insertFill(SystemMetaObject.forObject(user));

        assertEquals(7L, user.getTenantId());
    }

    @Test
    void enabledIsolationUsesCurrentTenant() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        User user = new User();
        TenantUtils.setTenantId(8L);

        new AutoFillMetaObjectHandler(properties)
                .insertFill(SystemMetaObject.forObject(user));

        assertEquals(8L, user.getTenantId());
    }

    @Test
    void enabledIsolationFailsWithoutTenantContext() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        AutoFillMetaObjectHandler handler = new AutoFillMetaObjectHandler(properties);

        assertThrows(IllegalStateException.class,
                () -> handler.insertFill(SystemMetaObject.forObject(new User())));
    }

    @Test
    void platformTablesAreNotAutomaticallyFilled() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        TenantUtils.setTenantId(9L);
        Tenant tenant = new Tenant();
        NotifyDelivery delivery = new NotifyDelivery();
        AutoFillMetaObjectHandler handler = new AutoFillMetaObjectHandler(properties);

        handler.insertFill(SystemMetaObject.forObject(tenant));
        handler.insertFill(SystemMetaObject.forObject(delivery));

        assertNull(tenant.getTenantId());
        assertNull(delivery.getTenantId());
    }

    @Test
    void explicitBypassSkipsTenantFill() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        TenantUtils.setTenantId(11L);
        User user = new User();

        TenantUtils.runWithoutTenantIsolation(() ->
                new AutoFillMetaObjectHandler(properties)
                        .insertFill(SystemMetaObject.forObject(user)));

        assertNull(user.getTenantId());
    }

    private static void initializeTableMetadata(Class<?> entityType) {
        MybatisConfiguration configuration = new MybatisConfiguration();
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(entityType.getName());
        TableInfoHelper.initTableInfo(assistant, entityType);
    }
}
