package com.eighteenChen.controller;


import com.eighteenChen.framework.common.util.BeanConvert;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import com.eighteenChen.LogEntity.LoginLog;
import com.eighteenChen.LogEntity.dto.LoginLogSaveDTO;
import com.eighteenChen.LogEntity.query.LoginLogQueryVO;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.LoginLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;

@Tag(name = "登录日志管理")
@RestController
@RequestMapping("loginLog")
public class LoginLogController {

    @Resource
    private LoginLogService loginLogService;

    @Operation(summary = "新增登录日志")
    @OperationLog(title = "登录日志", businessType = "INSERT")
    @PostMapping("add")
    public Result addLoginLog(@RequestBody LoginLogSaveDTO request){
        LoginLog loginLog = BeanConvert.to(request, LoginLog.class);
        boolean b = loginLogService.saveOrUpdateLog(loginLog);
        return Result.success(b);
    }

    @Operation(summary = "分页查询登录日志")
    @GetMapping
    public Result findPage(@Valid LoginLogQueryVO query) {
        LambdaQueryWrapperX<LoginLog> queryWrapper = new LambdaQueryWrapperX<LoginLog>()
                .likeIfPresent(LoginLog::getUsername, query.getUsername())
                .likeIfPresent(LoginLog::getIp, query.getIpaddr())
                .orderByDesc(LoginLog::getId);
        return Result.success(loginLogService.page(new Page<>(query.getPageNum(), query.getPageSize()), queryWrapper));
    }

    @Operation(summary = "删除登录日志")
    @OperationLog(title = "登录日志", businessType = "DELETE")
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Integer id) {
        return Result.success(loginLogService.removeById(id));
    }

    @Operation(summary = "清空登录日志")
    @OperationLog(title = "登录日志", businessType = "DELETE")
    @DeleteMapping("/clean")
    public Result clean() {
        return Result.success(loginLogService.remove(new LambdaQueryWrapper<>()));
    }

    /**
     * 查询用户是否在此设备登录过
     * @param username 用户名
     * @param ip IP 地址
     * @return 登录记录
     */
    @Operation(summary = "查询用户设备登录记录")
    @GetMapping("{username}/{ip}")
    public Result GetOne( @PathVariable String username,@PathVariable String ip){
        LoginLog loginLog = loginLogService.getOneLog(username,ip);
        return Result.success(loginLog);
    }
}
