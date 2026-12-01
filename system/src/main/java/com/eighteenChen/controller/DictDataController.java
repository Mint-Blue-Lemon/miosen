package com.eighteenChen.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.ManagementEntity.DictData;
import com.eighteenChen.ManagementEntity.dto.DictDataSaveDTO;
import com.eighteenChen.ManagementEntity.query.DictDataQueryVO;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.IDictDataService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;

/**
 * 字典数据管理控制器
 */
@Tag(name = "字典数据管理")
@RestController
@RequestMapping("/dict/data")
public class DictDataController {

    @Resource
    private IDictDataService dictDataService;

    @Operation(summary = "新增或修改字典数据")
    @OperationLog(title = "字典数据管理", businessType = "UPDATE")
    @PlatformAdminOnly
    @PostMapping
    public Result save(@RequestBody @Valid DictDataSaveDTO request) {
        return Result.success(dictDataService.saveDictData(request));
    }

    @Operation(summary = "删除字典数据")
    @OperationLog(title = "字典数据管理", businessType = "DELETE")
    @PlatformAdminOnly
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        return Result.success(dictDataService.removeDictData(id));
    }

    /**
     * 根据字典类型查询数据列表
     */
    @Operation(summary = "根据字典类型查询数据")
    @GetMapping("/type/{type}")
    public Result findByType(@PathVariable String type) {
        return Result.success(dictDataService.findByType(type));
    }

    /**
     * 根据字典类型查询树形数据
     */
    @Operation(summary = "根据字典类型查询树形数据")
    @GetMapping("/type/{type}/tree")
    public Result findTreeByType(@PathVariable String type) {
        return Result.success(dictDataService.findTreeByType(type));
    }

    @Operation(summary = "查询字典数据详情")
    @GetMapping("/{id}")
    public Result findOne(@PathVariable Long id) {
        return Result.success(dictDataService.getById(id));
    }

    @Operation(summary = "分页查询字典数据")
    @GetMapping("/page")
    public Result findPage(@Valid DictDataQueryVO query) {
        LambdaQueryWrapper<DictData> queryWrapper = new LambdaQueryWrapper<DictData>()
                .eq(DictData::getType, query.getType())
                .like(query.getLabel() != null && !query.getLabel().isEmpty(), DictData::getLabel, query.getLabel())
                .orderByAsc(DictData::getOrderNum);
        return Result.success(dictDataService.page(new Page<>(query.getPageNum(), query.getPageSize()), queryWrapper));
    }
}
