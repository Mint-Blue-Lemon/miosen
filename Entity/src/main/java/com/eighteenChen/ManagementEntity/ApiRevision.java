package com.eighteenChen.ManagementEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 接口定义历史，平台全局能力，不按租户隔离。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_api_revision")
public class ApiRevision extends BaseEntity<ApiRevision> {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long apiId;
    private String apiVersion;
    private Long revision;
    private String changeType;
    private String releaseId;
    private String appVersion;
    private Long generation;
    private String summary;
    private String diffJson;
    @TableField(select = false)
    private String snapshotJson;
}
