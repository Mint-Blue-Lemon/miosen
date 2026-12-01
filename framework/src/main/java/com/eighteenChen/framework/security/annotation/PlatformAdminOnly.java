package com.eighteenChen.framework.security.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 平台级功能标记。
 *
 * <p>标注在 Controller 类或方法上时，只有平台管理员（ROLE_ADMIN）可以访问，
 * 与 sys_api.perm_type 和角色菜单授权无关。</p>
 *
 * <p>用于全局菜单、接口策略、通知维护等平台能力，避免误授菜单后扩大租户权限。</p>
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface PlatformAdminOnly {
}
