package com.eighteenChen.ManagementEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

/**
 * 上传方式配置实体
 */
@Data
@TableName("sys_upload_config")
public class UploadConfig extends BaseEntity<UploadConfig> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 配置名称 */
    private String name;

    /** 存储类型（oss/local/cos/minio） */
    private String storageType;

    /** 是否默认存储（0否 1是） */
    private Integer isDefault;

    /** 状态（0正常 1停用） */
    private Integer status;

    /** 访问域名 */
    private String domain;

    /** 桶名称 */
    private String bucket;

    /** 地域节点 */
    private String endpoint;

/** AccessKey 访问密钥。 */
    private String accessKey;

/** SecretKey 私密密钥。 */
    private String secretKey;

    /** 基础存储路径 */
    private String basePath;

    /** 本地存储路径 */
    private String localPath;

    /** 单文件大小限制（字节） */
    private Long maxSize;

    /** 允许的文件类型 */
    private String allowedTypes;

    /** 备注 */
    private String remark;
}
