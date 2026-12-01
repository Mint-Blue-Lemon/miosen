package com.eighteenChen.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.ExcelWriter;
import com.alibaba.fastjson2.JSON;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.LoginUser;
import com.eighteenChen.ManagementEntity.ExportTask;
import com.eighteenChen.UserEntity.dto.UserDTO;
import com.eighteenChen.UserEntity.query.UserQueryVO;
import com.eighteenChen.framework.common.exception.ServiceException;
import com.eighteenChen.framework.common.exception.UnauthorizedException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.mapper.ExportTaskMapper;
import com.eighteenChen.service.IExportTaskService;
import com.eighteenChen.service.IUserService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

@Slf4j
@Service
public class ExportTaskServiceImpl extends ServiceImpl<ExportTaskMapper, ExportTask> implements IExportTaskService {

    private static final int EXPORT_PAGE_SIZE = 500;
    private static final long MAX_EXCEL_DATA_ROWS = 1_048_575L;

    @Resource
    private IUserService userService;

    @Resource(name = "exportTaskExecutor")
    private Executor exportTaskExecutor;

    @Value("${sys.export.dir:#{systemProperties['java.io.tmpdir'] + '/miosen-export'}}")
    private String exportDir;

    @Override
    public ExportTask createAndExecute(String taskName, String exportType, String queryParams, Long userId) {
        LoginUser operator = SecurityUtils.getCheckUser();
        if (operator == null || userId == null || !userId.equals(operator.getId())) {
            throw new UnauthorizedException(Constants.CODE_1005, "用户未登录");
        }
        // 创建任务记录
        ExportTask task = new ExportTask();
        task.setTaskName(taskName);
        task.setExportType(exportType);
        task.setStatus("pending");
        task.setProgress(0);
        task.setProcessedRows(0L);
        task.setQueryParams(queryParams);
        task.setUserId(userId);
        if (!save(task) || task.getId() == null) {
            throw new ServiceException(Constants.CODE_1100, "导出任务创建失败");
        }

        try {
            exportTaskExecutor.execute(captureRequestContext(() -> executeExport(task.getId(), exportType)));
        } catch (RejectedExecutionException e) {
            String message = "导出队列繁忙，请稍后重试";
            baseMapper.update(null, activeUpdate(task.getId(), "pending")
                    .set(ExportTask::getStatus, "failed")
                    .set(ExportTask::getErrorMsg, message));
            throw new ServiceException(Constants.CODE_1100, message);
        }

        return task;
    }

    static Runnable captureRequestContext(Runnable action) {
        SecurityContext requestContext = SecurityContextHolder.createEmptyContext();
        requestContext.setAuthentication(SecurityContextHolder.getContext().getAuthentication());
        TenantUtils.TenantContextSnapshot tenantContext = TenantUtils.captureContext();
        return () -> {
            SecurityContext previousContext = SecurityContextHolder.getContext();
            try {
                SecurityContextHolder.setContext(requestContext);
                TenantUtils.runWithContext(tenantContext, action);
            } finally {
                if (previousContext.getAuthentication() == null) {
                    SecurityContextHolder.clearContext();
                } else {
                    SecurityContextHolder.setContext(previousContext);
                }
            }
        };
    }

    @Override
    public List<ExportTask> getUserTasks(Long userId, int limit) {
        return baseMapper.selectList(userId, limit);
    }

    @Override
    public boolean cancelTask(Long taskId, Long userId) {
        if (taskId == null || userId == null) return false;
        return baseMapper.update(null, Wrappers.<ExportTask>lambdaUpdate()
                .eq(ExportTask::getId, taskId)
                .eq(ExportTask::getUserId, userId)
                .eq(ExportTask::getIsDeleted, 0)
                .in(ExportTask::getStatus, "pending", "processing")
                .set(ExportTask::getStatus, "failed")
                .set(ExportTask::getErrorMsg, "用户取消")) == 1;
    }

    private void executeExport(Long taskId, String exportType) {
        ExportTask task = getById(taskId);
        if (task == null) return;

        if (baseMapper.update(null, activeUpdate(taskId, "pending")
                .set(ExportTask::getStatus, "processing")
                .set(ExportTask::getProgress, 10)) != 1) return;

        try {
            // 根据导出类型执行不同的导出逻辑
            switch (exportType) {
                case "user" -> exportUsers(task);
                default -> throw new ValidationException("不支持的导出类型: " + exportType);
            }
        } catch (CancellationException e) {
            log.info("导出任务已取消, taskId={}", taskId);
        } catch (Exception e) {
            log.error("导出任务失败, taskId={}, error={}", taskId, e.getMessage(), e);
            baseMapper.update(null, activeUpdate(taskId, "processing")
                    .set(ExportTask::getStatus, "failed")
                    .set(ExportTask::getErrorMsg, StrUtil.maxLength(e.getMessage(), 500)));
        }
    }

    private LambdaUpdateWrapper<ExportTask> activeUpdate(Long taskId, String status) {
        return Wrappers.<ExportTask>lambdaUpdate()
                .eq(ExportTask::getId, taskId)
                .eq(ExportTask::getIsDeleted, 0)
                .eq(ExportTask::getStatus, status);
    }

    private void updateProgress(ExportTask task, long total, long processed, int progress) {
        int updated = baseMapper.update(null, activeUpdate(task.getId(), "processing")
                .set(ExportTask::getTotalRows, total)
                .set(ExportTask::getProcessedRows, processed)
                .set(ExportTask::getProgress, progress));
        if (updated != 1) throw new CancellationException("导出任务已取消");
        task.setTotalRows(total);
        task.setProcessedRows(processed);
        task.setProgress(progress);
    }

    void exportUsers(ExportTask task) {
        UserQueryVO query = StrUtil.isBlank(task.getQueryParams())
                ? new UserQueryVO() : JSON.parseObject(task.getQueryParams(), UserQueryVO.class);
        if (query == null) {
            query = new UserQueryVO();
        }
        query.setPageNum(1);
        query.setPageSize(EXPORT_PAGE_SIZE);
        // 与列表共用查询入口，租户、部门数据权限及筛选条件不可由异步线程绕过。
        Page<UserDTO> firstPage = userService.findPage(query);
        long total = firstPage.getTotal();
        if (total > MAX_EXCEL_DATA_ROWS) {
            throw new ValidationException("导出记录超过 Excel 单表上限，请缩小筛选范围");
        }
        updateProgress(task, total, 0, 20);

        // 创建导出目录
        File dir = new File(exportDir);
        if (!dir.exists() && !dir.mkdirs()) {
            throw new ServiceException(Constants.CODE_1100, "导出目录创建失败: " + dir.getAbsolutePath());
        }

        String fileName = "用户数据_" + task.getId() + ".xlsx";
        String filePath = exportDir + File.separator + fileName;

        long processed = 0;
        try {
            try (ExcelWriter writer = ExcelUtil.getBigWriter(EXPORT_PAGE_SIZE);
                 OutputStream out = new FileOutputStream(filePath)) {

                writer.addHeaderAlias("id", "ID");
                writer.addHeaderAlias("username", "用户名");
                writer.addHeaderAlias("nickname", "昵称");
                writer.addHeaderAlias("email", "邮箱");
                writer.addHeaderAlias("phone", "手机号");
                writer.addHeaderAlias("address", "地址");
                writer.addHeaderAlias("role", "角色");
                writer.addHeaderAlias("gender", "性别");
                writer.addHeaderAlias("createTime", "创建时间");
                writer.setOnlyAlias(true);

                boolean headerWritten = false;
                for (int pageNumber = 1; processed < total; pageNumber++) {
                    Page<UserDTO> page;
                    if (pageNumber == 1) {
                        page = firstPage;
                    } else {
                        query.setPageNum(pageNumber);
                        page = userService.findPage(query);
                    }
                    List<UserDTO> batch = page.getRecords();
                    if (batch == null || batch.isEmpty()) {
                        break;
                    }
                    writer.write(batch, !headerWritten);
                    headerWritten = true;
                    processed += batch.size();
                    updateProgress(task, total, processed, 20 + (int) (60.0 * processed / total));
                }
                if (!headerWritten) {
                    writer.writeHeadRow(List.of("ID", "用户名", "昵称", "邮箱", "手机号", "地址", "角色", "性别", "创建时间"));
                }

                if (processed != total) {
                    throw new ServiceException(Constants.CODE_1100, "导出期间用户数据发生变化，请重试");
                }

                writer.flush(out, true);
            }

            File file = new File(filePath);
            if (baseMapper.update(null, activeUpdate(task.getId(), "processing")
                    .set(ExportTask::getFileName, fileName)
                    .set(ExportTask::getFileSize, file.length())
                    .set(ExportTask::getProcessedRows, processed)
                    .set(ExportTask::getProgress, 100)
                    .set(ExportTask::getStatus, "completed")) != 1) {
                throw new CancellationException("导出任务已取消");
            }
            task.setFileName(fileName);
            task.setFileSize(file.length());
            task.setProcessedRows(processed);
            task.setProgress(100);
            task.setStatus("completed");
            log.info("导出任务完成, taskId={}, fileName={}, size={}", task.getId(), fileName, file.length());
        } catch (Exception e) {
            try {
                Files.deleteIfExists(new File(filePath).toPath());
            } catch (Exception cleanupError) {
                log.warn("清理导出临时文件失败, taskId={}, path={}", task.getId(), filePath, cleanupError);
            }
            if (e instanceof CancellationException cancellation) throw cancellation;
            if (e instanceof ServiceException serviceException) throw serviceException;
            throw new ServiceException(Constants.CODE_1100, "导出文件写入失败: " + e.getMessage());
        }
    }
}
