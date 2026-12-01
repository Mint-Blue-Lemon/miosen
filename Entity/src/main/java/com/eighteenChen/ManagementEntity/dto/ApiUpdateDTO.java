package com.eighteenChen.ManagementEntity.dto;

import lombok.Data;

@Data
public class ApiUpdateDTO {
    private Long id;
    private String path;
    private String httpMethod;
    private String serviceName;
    private String module;
    private String summary;
    private String description;
    private Integer permType;
    private String apiVersion;
    private Integer isDeprecated;
    private Integer status;
    private Long version;
}
