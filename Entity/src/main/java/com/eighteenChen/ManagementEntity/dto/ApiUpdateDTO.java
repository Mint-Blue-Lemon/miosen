package com.eighteenChen.ManagementEntity.dto;

import lombok.Data;

@Data
public class ApiUpdateDTO {
    @jakarta.validation.constraints.NotNull
    private Long id;
    private String path;
    private String httpMethod;
    private String serviceName;
    private String module;
    private String summary;
    private String description;
    @jakarta.validation.constraints.NotNull
    @jakarta.validation.constraints.Min(0)
    @jakarta.validation.constraints.Max(2)
    private Integer permType;
    private String apiVersion;
    private Integer isDeprecated;
    @jakarta.validation.constraints.Min(0)
    @jakarta.validation.constraints.Max(1)
    private Integer status;
    @jakarta.validation.constraints.NotNull
    private Long version;
}
