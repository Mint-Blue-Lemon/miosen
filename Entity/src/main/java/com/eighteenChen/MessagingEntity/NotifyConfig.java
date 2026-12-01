package com.eighteenChen.MessagingEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

/**
 * 通知配置实体
 */
@Data
@TableName("sys_notify_config")
public class NotifyConfig extends BaseEntity<NotifyConfig> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 通知编码 */
    private String code;

    /** 通知名称 */
    private String name;

    /** 业务类型：NOTIFICATION/VERIFICATION_CODE/MARKETING/ACTIVITY/ACCOUNT */
    private String bizType;

    /** 状态（0正常 1停用） */
    private Integer status;

    /** 备注 */
    private String remark;
}
