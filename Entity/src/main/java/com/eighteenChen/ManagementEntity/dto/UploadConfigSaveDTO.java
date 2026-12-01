package com.eighteenChen.ManagementEntity.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class UploadConfigSaveDTO {
    private Long id;
    @NotBlank(message = "配置名称不能为空")
    private String name;
    @NotBlank(message = "存储类型不能为空")
    private String storageType;
    private Integer isDefault;
    private Integer status;
    private String domain;
    private String bucket;
    private String endpoint;
    private String accessKey;
    private String secretKey;
    private String basePath;
    private String localPath;
    private Long maxSize;
    private String allowedTypes;
    private String remark;
    private Long version;
}
