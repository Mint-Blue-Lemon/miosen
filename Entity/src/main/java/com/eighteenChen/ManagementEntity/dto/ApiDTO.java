package com.eighteenChen.ManagementEntity.dto;

import lombok.Data;

import java.util.Date;
import java.util.Map;

@Data
public class ApiDTO {
    private Long id;
    private String serviceName;
    private String httpMethod;
    private String path;
    private String apiVersion;
    private java.util.List<String> availableVersions;
    private String description;
    private String module;
    private Integer status;
    private Integer permType;
    private Integer isDeprecated;
    private String deprecatedNote;
    private String signatureHash;
    private Long revision;
    private String changeType;
    private Date changedAt;
    private Long version;
    private Long createBy;
    private Date createTime;
    private Long updateBy;
    private Date updateTime;
    private Integer isDeleted;
    private Map<String, Object> params;
}
