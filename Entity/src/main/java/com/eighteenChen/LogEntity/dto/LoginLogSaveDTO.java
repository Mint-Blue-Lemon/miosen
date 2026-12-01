package com.eighteenChen.LogEntity.dto;

import lombok.Data;

@Data
public class LoginLogSaveDTO {
    private Integer id;
    private String username;
    private String ip;
    private String device;
    private String platform;
    private Integer power;
    private String modificationTime;
    private String loginTime;
}
