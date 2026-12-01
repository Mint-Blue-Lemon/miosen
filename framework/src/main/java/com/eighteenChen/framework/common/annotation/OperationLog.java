package com.eighteenChen.framework.common.annotation;

import java.lang.annotation.*;

/**
 * 操作日志注解
 * 标注在Controller方法上，自动记录操作日志到sys_oper_log
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OperationLog {

    /**
     * 模块标题，如 "用户管理"
     */
    String title() default "";

    /**
     * 操作类型：INSERT, UPDATE, DELETE, QUERY, EXPORT, IMPORT, OTHER
     */
    String businessType() default "OTHER";

    /**
     * 是否保存请求参数
     */
    boolean saveParam() default true;

    /**
     * 是否保存返回结果
     */
    boolean saveResult() default true;
}
