package com.eighteenChen.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 标记实体字段为文件引用字段
 * MyBatis-Plus Interceptor 自动追踪此字段的文件URL变化，维护引用计数
 */
@Target(ElementType.FIELD)
@Retention(RetentionPolicy.RUNTIME)
public @interface FileRef {

    /** 引用表名，默认自动取实体的 @TableName 值 */
    String table() default "";

    /** 引用字段名，默认取属性名 */
    String field() default "";
}
