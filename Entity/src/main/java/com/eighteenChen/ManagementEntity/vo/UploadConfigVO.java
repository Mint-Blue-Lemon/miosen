package com.eighteenChen.ManagementEntity.vo;

import lombok.Data;

/**
 * 上传配置管理响应。
 *
 * <p>访问凭据只允许服务端使用，管理接口仅返回其是否已配置。</p>
 */
@Data
public class UploadConfigVO {

    private Long id;
    private String name;
    private String storageType;
    private Integer isDefault;
    private Integer status;
    private String domain;
    private String bucket;
    private String endpoint;
    private String basePath;
    private String localPath;
    private Long maxSize;
    private String allowedTypes;
    private String remark;
    private Long version;
    private Boolean accessKeyConfigured;
    private Boolean secretKeyConfigured;
}
