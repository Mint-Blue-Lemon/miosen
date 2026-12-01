package com.eighteenChen.framework.security.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 登录即可访问，无需在接口管理中绑定菜单。
 *
 * <p>用于个人中心、修改本人资料、修改本人密码这类"任何登录用户都必须能用"的接口。
 * 若不加此注解，新接口默认按 perm_type = 0 登记，必须在接口管理中绑定菜单，
 * 否则普通用户调用会被拒绝（403「接口尚未配置菜单权限」）。</p>
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface LoginRequired {
}