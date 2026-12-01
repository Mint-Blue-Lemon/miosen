package com.eighteenChen.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.ManagementEntity.DictType;
import com.eighteenChen.ManagementEntity.dto.DictTypeSaveDTO;
import com.eighteenChen.ManagementEntity.query.DictTypeQueryVO;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.IDictTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;

/**
 * 字典类型管理控制器
 */
@Tag(name = "字典类型管理")
@RestController
@RequestMapping("/dict/type")
public class DictTypeController {

    @Resource
    private IDictTypeService dictTypeService;

    @Operation(summary = "新增或修改字典类型")
    @OperationLog(title = "字典类型管理", businessType = "UPDATE")
    @PlatformAdminOnly
    @PostMapping
    public Result save(@RequestBody @Valid DictTypeSaveDTO request) {
        return Result.success(dictTypeService.saveDictType(request));
    }

    @Operation(summary = "删除字典类型")
    @OperationLog(title = "字典类型管理", businessType = "DELETE")
    @PlatformAdminOnly
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        return Result.success(dictTypeService.removeDictType(id));
    }

    @Operation(summary = "查询所有字典类型")
    @GetMapping
    public Result findAll() {
        return Result.success(dictTypeService.list());
    }

    @Operation(summary = "查询字典类型详情")
    @GetMapping("/{id}")
    public Result findOne(@PathVariable Long id) {
        return Result.success(dictTypeService.getById(id));
    }

    @Operation(summary = "分页查询字典类型")
    @GetMapping("/page")
    public Result findPage(@Valid DictTypeQueryVO query) {
        LambdaQueryWrapper<DictType> queryWrapper = new LambdaQueryWrapper<DictType>()
                .like(query.getName() != null && !query.getName().isEmpty(), DictType::getName, query.getName())
                .orderByDesc(DictType::getId);
        return Result.success(dictTypeService.page(new Page<>(query.getPageNum(), query.getPageSize()), queryWrapper));
    }
}
