package com.eighteenChen.MessagingEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

/**
 * 通知渠道模板实体
 */
@Data
@TableName("sys_notify_channel_template")
public class NotifyChannelTemplate extends BaseEntity<NotifyChannelTemplate> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 关联通知配置ID */
    private Long configId;

    /** 渠道：site/email/sms */
    private String channel;

    /** 此模板使用的平台维护服务商账号。 */
    private Long channelAccountId;

    /** 标题模板 */
    private String titleTemplate;

    /** 内容模板（支持 ${var} 变量替换） */
    private String contentTemplate;

    /** 短信服务商模板编码。 */
    private String providerTemplateCode;

    /** 短信服务商签名名称。 */
    private String providerSignName;

    /** 短信服务商参数 JSON 模板。 */
    private String providerParamsTemplate;

    /** 状态（0正常 1停用） */
    private Integer status;

    /** 备注 */
    private String remark;
}
