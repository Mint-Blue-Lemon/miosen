package com.eighteenChen.MessagingEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;

import java.util.Date;

/**
 * 平台通知的一次渠道投递尝试。
 */
@Data
@TableName("sys_notify_delivery")
public class NotifyDelivery extends BaseEntity<NotifyDelivery> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String requestId;
    private String businessKey;
    private Long configId;
    private String configCode;
    private String bizType;
    private Long channelTemplateId;
    private Long channelAccountId;
    private String channel;
    private Long userId;

    @JsonIgnore
    private String recipient;

    private String title;
    private String content;
    private String templateParams;
    private String providerTemplateCode;
    private String providerSignName;
    private String providerParams;
    private String status;
    private Integer attemptCount;
    private Integer maxAttempts;
    private Date nextRetryTime;
    private String lastErrorCode;
    private String lastErrorMessage;
    private String providerRequestId;
    private String providerSerialNo;
    private Date sentTime;
}
