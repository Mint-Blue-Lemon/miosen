package com.eighteenChen.controller;


import com.eighteenChen.UserEntity.dto.RoleSaveDTO;
import com.eighteenChen.UserEntity.query.RoleQueryVO;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.IRoleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.util.List;

/**
 * <p>
 * 前端控制器
 * </p>
 *
 * @author
 * @since
 */
@Tag(name = "角色管理")
@RestController
@RequestMapping("/role")
public class RoleController {

    @Resource
    private IRoleService roleService;

    @Operation(summary = "新增或修改角色")
    @OperationLog(title = "角色管理", businessType = "UPDATE")
    @PostMapping
    public Result save(@RequestBody RoleSaveDTO request) {
        return Result.success(roleService.saveOrUpdateRole(request));
    }

    @Operation(summary = "删除角色")
    @OperationLog(title = "角色管理", businessType = "DELETE")
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Integer id) {
        roleService.removeById(id);
        return Result.success();
    }

    @Operation(summary = "批量删除角色")
    @OperationLog(title = "角色管理", businessType = "DELETE")
    @PostMapping("/del/batch")
    public Result deleteBatch(@RequestBody List<Integer> ids) {
        roleService.removeByIds(ids);
        return Result.success();
    }

    @Operation(summary = "查询所有角色")
    @GetMapping
    public Result findAll() {
        return Result.success(roleService.list());
    }

    @Operation(summary = "查询角色详情")
    @GetMapping("/{id}")
    public Result findOne(@PathVariable Integer id) {
        return Result.success(roleService.getById(id));
    }

    @Operation(summary = "分页查询角色")
    @GetMapping("/page")
    public Result findPage(@Valid RoleQueryVO query) {
        return Result.success(roleService.pageRole(query));
    }

    /**
     * 绑定角色和菜单的关系
     * @param roleId 角色id
     * @param menuIds 菜单id数组
     * @return 绑定结果
     */
    @Operation(summary = "绑定角色菜单关系")
    @OperationLog(title = "角色管理", businessType = "UPDATE")
    @PostMapping("/roleMenu/{roleId}")
    public Result roleMenu(@PathVariable Integer roleId, @RequestBody List<Integer> menuIds , @RequestParam(defaultValue = "true") Boolean linkage) {
        roleService.setRoleMenu(roleId, menuIds,linkage);
        return Result.success();
    }

    @Operation(summary = "查询角色菜单关系")
    @GetMapping("/roleMenu/{roleId}")
    public Result getRoleMenu(@PathVariable Integer roleId) {
        return Result.success( roleService.getRoleMenu(roleId));
    }

}
