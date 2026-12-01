package com.eighteenChen.ManagementEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

/**
 * API接口实体
 */
@Data
@TableName("sys_api")
public class Api extends BaseEntity<Api> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 服务名(Management/Common/Messaging) */
    private String serviceName;

    /** HTTP方法(GET/POST/PUT/DELETE) */
    private String httpMethod;

    /** 完整路径(含context-path) */
    private String path;

    /** 接口版本（业务版本，如 v1/v2） */
    private String apiVersion;

    /** 接口描述 */
    private String description;

    /** 所属模块 */
    private String module;

    /** 状态(0正常 1停用) */
    private Integer status;

    /** 权限类型（0需菜单授权 1登录后开放 2匿名公开） */
    private Integer permType;

    /** 是否已弃用 */
    private Integer isDeprecated;

    /** 弃用说明 */
    private String deprecatedNote;

    /** 接口签名哈希，用于增量同步判定 */
    private String signatureHash;
}
