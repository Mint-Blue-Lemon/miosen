package com.eighteenChen.MessagingEntity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class NotifyChannelAccountTestDTO {

    @NotBlank(message = "接收人不能为空")
    private String recipient;

    private String title;
    private String content;
    private String providerTemplateCode;
    private String providerSignName;
    private String providerParams;
}
