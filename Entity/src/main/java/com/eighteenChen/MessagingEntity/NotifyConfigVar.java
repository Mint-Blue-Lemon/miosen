package com.eighteenChen.MessagingEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

/**
 * 通知配置变量实体
 */
@Data
@TableName("sys_notify_config_var")
public class NotifyConfigVar extends BaseEntity<NotifyConfigVar> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联通知配置ID */
    private Long configId;

    /** 变量名称（中文） */
    private String varName;

    /** 变量编码（模板中使用） */
    private String varCode;

    /** 数据类型：STRING/NUMBER/DATE/BOOLEAN */
    private String dataType;

    /** 示例值 */
    private String exampleValue;

    /** 是否必填（0否 1是） */
    private Integer required;

    /** 排序 */
    private Integer sortOrder;

    /** 备注 */
    private String remark;
}
