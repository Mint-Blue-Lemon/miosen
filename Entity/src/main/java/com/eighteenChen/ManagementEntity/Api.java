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

    /** 汇总展示的业务版本；菜单、权限仍由此逻辑接口统一维护。 */
    private String apiVersion;

    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private java.util.List<String> availableVersions;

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

    /** 接口定义修订号，与乐观锁版本和业务版本独立。 */
    private Long revision;

    private String changeType;

    private java.util.Date changedAt;

    private String contractHash;

    @com.baomidou.mybatisplus.annotation.TableField(select = false)
    private String contractJson;
}
