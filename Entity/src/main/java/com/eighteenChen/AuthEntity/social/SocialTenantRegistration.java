package com.eighteenChen.AuthEntity.social;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.util.Date;

@Data
@TableName("sys_social_tenant_registration")
public class SocialTenantRegistration implements Serializable {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String providerType;
    private String providerUserId;
    private Long tenantId;
    private Date createTime;
}
