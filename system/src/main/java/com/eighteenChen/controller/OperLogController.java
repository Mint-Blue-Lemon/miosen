package com.eighteenChen.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.LogEntity.OperLog;
import com.eighteenChen.LogEntity.query.OperLogQueryVO;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import com.eighteenChen.mapper.OperLogMapper;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;

/**
 * 操作日志控制器
 */
@Tag(name = "操作日志管理")
@RestController
@RequestMapping("/operLog")
public class OperLogController {

    @Resource
    private OperLogMapper operLogMapper;

    /**
     * 分页查询操作日志
     */
    @Operation(summary = "分页查询操作日志")
    @GetMapping
    public Result list(@Valid OperLogQueryVO query) {
        LambdaQueryWrapperX<OperLog> wrapper = new LambdaQueryWrapperX<OperLog>()
                .likeIfPresent(OperLog::getTitle, query.getTitle())
                .likeIfPresent(OperLog::getOperName, query.getOperName())
                .eqIfPresent(OperLog::getStatus, query.getStatus())
                .orderByDesc(OperLog::getOperTime);
        return Result.success(operLogMapper.selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper));
    }

    /**
     * 根据ID查询操作日志
     */
    @Operation(summary = "查询操作日志详情")
    @GetMapping("/{id}")
    public Result getById(@PathVariable Long id) {
        return Result.success(operLogMapper.selectById(id));
    }

    /**
     * 清空操作日志
     */
    @Operation(summary = "清空操作日志")
    @OperationLog(title = "操作日志", businessType = "DELETE")
    @DeleteMapping("/clean")
    public Result clean() {
        operLogMapper.delete(new LambdaQueryWrapper<>());
        return Result.success();
    }

    /**
     * 删除操作日志
     */
    @Operation(summary = "删除操作日志")
    @OperationLog(title = "操作日志", businessType = "DELETE")
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        return Result.success(operLogMapper.deleteById(id));
    }
}
