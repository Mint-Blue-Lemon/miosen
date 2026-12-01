package com.eighteenChen.framework.security.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 声明接口对未登录访客开放（对应 sys_api.perm_type = 2）。
 *
 * <p>用途：登录页配置、第三方登录回调、客户验收页等必须在登录前访问的端点。
 * 标注后接口启动同步时自动登记为公开策略，避免“新接口默认 perm_type=0 且未绑定菜单，
 * 导致连登录页自己都拿不到配置”这类问题。</p>
 *
 * <p>注意：公开只代表“不需要登录”，业务侧仍必须在方法内部自行校验一次性令牌、
 * 其他敏感凭据，禁止把租户数据暴露给匿名请求。</p>
 */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface PublicApi {

    /** 公开原因，便于审计。 */
    String value() default "";
}
