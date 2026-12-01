package com.eighteenChen.controller;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.eighteenChen.ManagementEntity.ExportTask;
import com.eighteenChen.framework.common.exception.NotFoundException;
import com.eighteenChen.framework.common.exception.UnauthorizedException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.service.IExportTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.io.File;
import java.io.FileInputStream;
import java.net.URLEncoder;
import java.util.List;

/**
 * 导出任务管理（查询/下载/取消/删除）
 * 创建任务由各业务 Controller 调用 ExportTaskService 完成
 */
@Tag(name = "导出任务管理")
@RestController
@RequestMapping("/export")
public class ExportController {

    @Resource
    private IExportTaskService exportTaskService;

    @Value("${sys.export.dir:#{systemProperties['java.io.tmpdir'] + '/miosen-export'}}")
    private String exportDir;

    private Long requireUserId() {
        Long userId = SecurityUtils.getUserId();
        if (userId == null || userId <= 0) {
            throw new UnauthorizedException(Constants.CODE_1005, "用户未登录");
        }
        return userId;
    }

    /** 查询任务状态（前端轮询） */
    @Operation(summary = "查询任务状态")
    @GetMapping("/status/{taskId}")
    public Result getTaskStatus(@PathVariable Long taskId) {
        Long userId = requireUserId();
        ExportTask task = exportTaskService.getById(taskId);
        if (task == null) {
            throw new NotFoundException(Constants.CODE_602, "任务不存在");
        }
        // 防越权：只允许查看自己的导出任务，避免 IDOR 泄露他人任务信息
        if (task.getUserId() == null || !task.getUserId().equals(userId)) {
            throw new NotFoundException(Constants.CODE_602, "任务不存在");
        }
        return Result.success(task);
    }

    /** 查询当前用户的任务列表 */
    @Operation(summary = "查询我的导出任务")
    @GetMapping("/my-tasks")
    public Result getMyTasks(@RequestParam(defaultValue = "20") int limit) {
        Long userId = requireUserId();
        List<ExportTask> tasks = exportTaskService.getUserTasks(userId, Math.max(1, Math.min(limit, 100)));
        return Result.success(tasks);
    }

    /** 下载导出文件 */
    @Operation(summary = "下载导出文件")
    @GetMapping("/download/{taskId}")
    public void download(@PathVariable Long taskId, HttpServletResponse response) throws Exception {
        // 先做归属校验：他人任务统一按「任务不存在」处理，避免通过状态码探测他人任务
        Long userId = requireUserId();
        ExportTask task = exportTaskService.getById(taskId);
        if (task == null || task.getUserId() == null || !task.getUserId().equals(userId)) {
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":602,\"msg\":\"任务不存在\"}");
            return;
        }
        if (!"completed".equals(task.getStatus())) {
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":400,\"msg\":\"文件不存在或任务未完成\"}");
            return;
        }
        File file = new File(exportDir + File.separator + task.getFileName());
        if (!file.exists()) {
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"code\":404,\"msg\":\"文件已过期或被删除\"}");
            return;
        }
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        String encodedName = URLEncoder.encode(task.getFileName(), "UTF-8");
        response.setHeader("Content-Disposition", "attachment;filename=" + encodedName);
        response.setContentLengthLong(file.length());
        try (FileInputStream fis = new FileInputStream(file);
             ServletOutputStream out = response.getOutputStream()) {
            byte[] buffer = new byte[8192];
            int len;
            while ((len = fis.read(buffer)) != -1) {
                out.write(buffer, 0, len);
            }
        }
    }

    /** 取消导出任务 */
    @Operation(summary = "取消导出任务")
    @PostMapping("/cancel/{taskId}")
    public Result cancelTask(@PathVariable Long taskId) {
        Long userId = requireUserId();
        ExportTask task = exportTaskService.getById(taskId);
        if (task == null || task.getUserId() == null || !task.getUserId().equals(userId)) {
            throw new NotFoundException(Constants.CODE_602, "任务不存在");
        }
        boolean success = exportTaskService.cancelTask(taskId, userId);
        if (!success) {
            throw new ValidationException(Constants.CODE_603, "任务已结束，无法取消");
        }
        return Result.success();
    }

    /** 删除导出任务 */
    @Operation(summary = "删除导出任务")
    @DeleteMapping("/{taskId}")
    public Result deleteTask(@PathVariable Long taskId) {
        Long userId = requireUserId();
        ExportTask task = exportTaskService.getById(taskId);
        if (task == null || task.getUserId() == null || !task.getUserId().equals(userId)) {
            throw new NotFoundException(Constants.CODE_602, "任务不存在");
        }
        if (!"completed".equals(task.getStatus()) && !"failed".equals(task.getStatus())) {
            throw new ValidationException(Constants.CODE_603, "任务仍在执行，请先取消");
        }
        boolean removed = exportTaskService.remove(Wrappers.<ExportTask>lambdaQuery()
                .eq(ExportTask::getId, taskId)
                .eq(ExportTask::getUserId, userId)
                .in(ExportTask::getStatus, "completed", "failed"));
        if (!removed) {
            throw new ValidationException(Constants.CODE_603, "任务状态已变化，请刷新后重试");
        }
        if (task.getFileName() != null) {
            File file = new File(exportDir + File.separator + task.getFileName());
            if (file.exists()) file.delete();
        }
        return Result.success();
    }
}
