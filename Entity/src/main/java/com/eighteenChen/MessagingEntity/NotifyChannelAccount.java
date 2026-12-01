package com.eighteenChen.MessagingEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

/**
 * 平台维护的通知渠道账号。
 */
@Data
@TableName("sys_notify_channel_account")
public class NotifyChannelAccount extends BaseEntity<NotifyChannelAccount> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String name;
    private String channel;
    private String provider;
    private Integer status;
    private Integer isDefault;
    private String host;
    private Integer port;
    private String username;

    @JsonIgnore
    private String secretCiphertext;

    private String senderAddress;
    private String regionId;
    private String accessKeyId;
    private String signName;
    private Integer sslEnabled;
    private Integer starttlsEnabled;
    private String description;
}
