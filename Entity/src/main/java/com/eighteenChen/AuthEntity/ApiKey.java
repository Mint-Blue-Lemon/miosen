package com.eighteenChen.AuthEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import com.eighteenChen.BaseEntity;

import java.util.Date;

/**
 * API密钥实体
 * 用于密钥认证，密钥绑定角色
 */
@Data
@TableName("sys_api_key")
public class ApiKey extends BaseEntity<ApiKey> {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 密钥名称 */
    private String keyName;

    /** 密钥值（UUID） */
    private String keySecret;

    /** 绑定的角色ID */
    private Long roleId;

    /** 绑定的角色标识（如 ROLE_ADMIN） */
    private String roleFlag;

    /** 状态：0正常 1停用 */
    private Integer status;

    /** 过期时间（null表示永不过期） */
    private Date expireTime;

    /** 描述 */
    private String description;
}
