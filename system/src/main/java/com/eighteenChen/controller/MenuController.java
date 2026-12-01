package com.eighteenChen.controller;


import com.eighteenChen.framework.common.util.BeanConvert;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.ManagementEntity.Dict;
import com.eighteenChen.LoginUser;
import com.eighteenChen.UserEntity.Menu;
import com.eighteenChen.UserEntity.dto.MenuSaveDTO;
import com.eighteenChen.UserEntity.query.MenuQueryVO;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.mapper.DictMapper;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.security.annotation.PlatformAdminOnly;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.service.IMenuAccessService;
import com.eighteenChen.service.IMenuService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.util.List;

/**
 * <p>
 * 后台动态菜单接口
 * </p>
 *
 * @author
 * @since
 */
@Tag(name = "菜单管理")
@RestController
@RequestMapping("/menu")
public class MenuController {

    @Resource
    private IMenuService menuService;

    @Resource
    private IMenuAccessService menuAccessService;

    //图标图标Mapper类
    @Resource
    private DictMapper dictMapper;

    @Operation(summary = "新增或修改菜单")
    @OperationLog(title = "菜单管理", businessType = "UPDATE")
    @PlatformAdminOnly
    @PostMapping
    public Result save(@RequestBody @Valid MenuSaveDTO request) {
        Menu menu = BeanConvert.to(MenuSaveDTO.class, Menu.class, request);
        if (menu.getVersion() == null && menu.getId() != null) {
            Menu db = menuService.getById(menu.getId());
            if (db != null) menu.setVersion(db.getVersion());
        }
        menuService.saveOrUpdate(menu);
        return Result.success(menu.getId());
    }

    @Operation(summary = "删除菜单")
    @OperationLog(title = "菜单管理", businessType = "DELETE")
    @PlatformAdminOnly
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Integer id) {
        menuService.removeById(id);
        return Result.success();
    }

    @Operation(summary = "批量删除菜单")
    @OperationLog(title = "菜单管理", businessType = "DELETE")
    @PlatformAdminOnly
    @PostMapping("/del/batch")
    public Result deleteBatch(@RequestBody List<Integer> ids) {
        menuService.removeByIds(ids);
        return Result.success();
    }

    /**
     * 返回当前操作员可分配的菜单 ID 集合。
     *
     * <p>不再直接返回平台全量菜单树：平台维护类菜单（菜单/字典/上传配置/接口管理）
     * 对企业账号不可见，避免通过该接口探知平台元数据。</p>
     */
    @Operation(summary = "查询可分配菜单ID")
    @GetMapping("/ids")
    public Result findAllIds() {
        LoginUser operator = SecurityUtils.getCheckUser();
        List<Menu> assignable = menuAccessService.getAssignableMenuTree(operator, null);
        return Result.success(assignable.stream().map(Menu::getId).toList());
    }

    @Operation(summary = "查询所有菜单")
    @GetMapping
    public Result findAll(@RequestParam(defaultValue = "") String name) {
        return Result.success(menuService.findMenus(name));
    }

    @Operation(summary = "查询菜单详情")
    @GetMapping("/{id}")
    public Result findOne(@PathVariable Integer id) {
        return Result.success(menuService.getById(id));
    }

    @Operation(summary = "分页查询菜单")
    @GetMapping("/page")
    public Result findPage(@Valid MenuQueryVO query) {
        LambdaQueryWrapper<Menu> queryWrapper = new LambdaQueryWrapper<Menu>()
                .like(query.getName() != null && !query.getName().isEmpty(), Menu::getName, query.getName())
                .orderByDesc(Menu::getId);
        return Result.success(menuService.page(new Page<>(query.getPageNum(), query.getPageSize()), queryWrapper));
    }

    @Operation(summary = "获取图标列表")
    @GetMapping("/icons")
    public Result getIcons() {
        LambdaQueryWrapper<Dict> queryWrapper = new LambdaQueryWrapper<Dict>()
                .eq(Dict::getType, Constants.DICT_TYPE_ICON);
        return Result.success(dictMapper.selectList(queryWrapper));
    }

    /**
     * 获取当前操作员可为目标角色或用户分配的菜单树。
     * 菜单树已由后端按角色和目标主体边界完成过滤。
     */
    @Operation(summary = "查询可分配菜单")
    @GetMapping("/assignable")
    public Result getAssignableMenus(@RequestParam(required = false) Long targetTenantId) {
        LoginUser operator = SecurityUtils.getCheckUser();
        return Result.success(menuAccessService.getAssignableMenuTree(operator, targetTenantId));
    }

}
