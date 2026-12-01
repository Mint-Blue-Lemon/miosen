package com.eighteenChen.MessagingEntity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class NotifyChannelAccountSaveDTO {
    private Long id;

    @NotBlank
    private String name;

    @NotBlank
    private String channel;

    @NotBlank
    private String provider;

    private Integer status;
    private Integer isDefault;
    private String host;
    private Integer port;
    private String username;
    private String secret;
    private String senderAddress;
    private String regionId;
    private String accessKeyId;
    private String signName;
    private Integer sslEnabled;
    private Integer starttlsEnabled;
    private String description;
    private Long version;
}
