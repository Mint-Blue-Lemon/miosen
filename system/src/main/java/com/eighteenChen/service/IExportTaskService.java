package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.ManagementEntity.ExportTask;

import java.util.List;

public interface IExportTaskService extends IService<ExportTask> {

    /**
     * 创建导出任务并异步执行
     */
    ExportTask createAndExecute(String taskName, String exportType, String queryParams, Long userId);

    /**
     * 获取用户的任务列表（最近的）
     */
    List<ExportTask> getUserTasks(Long userId, int limit);

    /**
     * 取消任务
     */
    boolean cancelTask(Long taskId, Long userId);
}
