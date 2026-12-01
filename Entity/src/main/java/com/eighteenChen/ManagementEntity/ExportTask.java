package com.eighteenChen.ManagementEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.eighteenChen.BaseEntity;
import lombok.Data;

/**
 * 导出任务实体
 * 支持大数据量异步导出，前端通过轮询获取进度
 */
@Data
@TableName("sys_export_task")
public class ExportTask extends BaseEntity<ExportTask> {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 任务名称（如 "用户数据导出"） */
    private String taskName;

    /** 导出类型（user/role/dept/...） */
    private String exportType;

    /** 任务状态：pending/processing/completed/failed */
    private String status;

    /** 进度百分比 0-100 */
    private Integer progress;

    /** 总记录数 */
    private Long totalRows;

    /** 已处理记录数 */
    private Long processedRows;

    /** 导出文件 ID（完成后关联 sys_file.id） */
    private Long fileId;

    /** 导出文件名 */
    private String fileName;

    /** 文件大小（字节） */
    private Long fileSize;

    /** 错误信息（失败时） */
    private String errorMsg;

    /** 查询条件 JSON（用于异步执行时还原查询） */
    private String queryParams;

    /** 操作人 ID */
    private Long userId;
}
