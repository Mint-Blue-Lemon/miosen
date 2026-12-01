package com.eighteenChen.AuthEntity.social;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

import java.util.Date;

@Data
@TableName("sys_tenant_invitation")
public class TenantInvitation extends BaseEntity<TenantInvitation> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String invitationCode;
    private Long deptId;
    private Long roleId;
    private Integer maxUses;
    private Integer usedCount;
    private Date expireTime;
    private Integer status;
}
