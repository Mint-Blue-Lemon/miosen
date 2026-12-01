package com.eighteenChen.UserEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_tenant")
public class Tenant extends BaseEntity<Tenant> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String tenantCode;

    private String name;

    /** 企业负责人，与平台代建操作者分开。 */
    private Long ownerUserId;

    private String contactName;

    private String contactPhone;

    private String domain;

    private String logoUrl;

    private Date expireTime;

    private Integer status;

    /** BaseEntity 中 remark 不持久化，租户表需要单独映射。 */
    private String remark;
}
