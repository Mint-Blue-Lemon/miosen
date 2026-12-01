package com.eighteenChen.ManagementEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Date;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_api_sync_state")
public class ApiSyncState extends BaseEntity<ApiSyncState> {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String serviceName;

    private String releaseId;

    private String appVersion;

    private String signatureHash;

    private String status;

    private Date syncTime;
}
