package com.eighteenChen.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分片上传记录
 */
@Data
@TableName("sys_upload_chunk")
public class UploadChunk {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 所属租户，租户隔离开启时由当前上下文自动填充。 */
    @TableField(value = "tenant_id", fill = FieldFill.INSERT)
    private Long tenantId;

    /** 上传任务ID */
    private String uploadId;

    /** 分片序号(从0开始) */
    private Integer chunkIndex;

    /** 总分片数 */
    private Integer totalChunks;

    /** 原始文件名 */
    private String fileName;

    /** 文件总大小 */
    private Long fileSize;

    /** 当前分片大小 */
    private Long chunkSize;

    /** 分片存储路径 */
    private String filePath;

    /** 上传用户ID */
    private Long userId;

    private LocalDateTime createTime;
}
