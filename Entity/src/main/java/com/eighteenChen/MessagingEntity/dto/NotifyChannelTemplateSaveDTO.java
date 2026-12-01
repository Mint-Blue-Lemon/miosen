package com.eighteenChen.MessagingEntity.dto;

import lombok.Data;

@Data
public class NotifyChannelTemplateSaveDTO {
    private Long id;
    private Long configId;
    private String channel;
    private Long channelAccountId;
    private String titleTemplate;
    private String contentTemplate;
    private String providerTemplateCode;
    private String providerSignName;
    private String providerParamsTemplate;
    private Integer status;
    private String remark;
    private Long version;
}
