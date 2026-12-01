package com.eighteenChen.AuthEntity.dto;

import lombok.Data;

import java.util.Date;
import java.util.Map;

@Data
public class ApiKeyDTO {
    private Long id;
    private String keyName;
    private String keySecret;
    private Long roleId;
    private String roleFlag;
    private Integer status;
    private Date expireTime;
    private String description;
    private Long version;
    private Long createBy;
    private Date createTime;
    private Long updateBy;
    private Date updateTime;
    private Integer isDeleted;
    private Map<String, Object> params;
}
