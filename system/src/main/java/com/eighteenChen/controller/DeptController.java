package com.eighteenChen.controller;

import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.UserEntity.Dept;
import com.eighteenChen.UserEntity.dto.DeptSaveDTO;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.IDeptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;

/**
 * 部门管理控制器
 */
@Tag(name = "部门管理")
@RestController
@RequestMapping("/dept")
public class DeptController {

    @Resource
    private IDeptService deptService;

    /**
     * 获取部门树形结构
     */
    @Operation(summary = "获取部门树形结构")
    @GetMapping("/tree")
    public Result getDeptTree() {
        return Result.success(deptService.findDeptTree());
    }

    /**
     * 查询所有部门（平级）
     */
    @Operation(summary = "查询所有部门")
    @GetMapping
    public Result findAll() {
        return Result.success(deptService.list());
    }

    /**
     * 根据ID查询部门
     */
    @Operation(summary = "查询部门详情")
    @GetMapping("/{id}")
    public Result findOne(@PathVariable Long id) {
        return Result.success(deptService.getById(id));
    }

    /**
     * 新增或更新部门
     */
    @Operation(summary = "新增或更新部门")
    @OperationLog(title = "部门管理", businessType = "UPDATE")
    @PostMapping
    public Result save(@RequestBody @Valid DeptSaveDTO request) {
        Dept dept = BeanConvert.to(DeptSaveDTO.class, Dept.class, request);
        if (dept.getVersion() == null && dept.getId() != null) {
            Dept dbDept = deptService.getById(dept.getId());
            if (dbDept != null) {
                dept.setVersion(dbDept.getVersion());
            }
        }
        return Result.success(deptService.saveOrUpdateWithAncestors(dept));
    }

    /**
     * 删除部门
     */
    @Operation(summary = "删除部门")
    @OperationLog(title = "部门管理", businessType = "DELETE")
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        return Result.success(deptService.removeDeptById(id));
    }
}
