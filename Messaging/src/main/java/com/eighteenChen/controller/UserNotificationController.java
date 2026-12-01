package com.eighteenChen.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.MessagingEntity.UserNotification;
import com.eighteenChen.framework.common.annotation.OperationLog;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.service.IUserNotificationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;

@RestController
@RequestMapping("notification")
@Slf4j
public class UserNotificationController {

    @Resource
    private IUserNotificationService userNotificationService;

    @GetMapping("/list")
    public Result list(
            @RequestParam(required = false) Integer isRead,
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "10") int pageSize) {
        Long userId = SecurityUtils.getUserId();
        Page<UserNotification> page = userNotificationService.findUserNotifications(userId, isRead, pageNum, pageSize);
        return Result.success(page);
    }

    @GetMapping("/unread/count")
    public Result getUnreadCount() {
        Long userId = SecurityUtils.getUserId();
        return Result.success(userNotificationService.getUnreadCount(userId));
    }

    @OperationLog(title = "用户通知", businessType = "UPDATE")
    @PutMapping("/read/{id}")
    public Result markAsRead(@PathVariable Long id) {
        Long userId = SecurityUtils.getUserId();
        return userNotificationService.markAsRead(id, userId) ? Result.success() : Result.error(Constants.CODE_602, "通知不存在或无权操作");
    }

    @OperationLog(title = "用户通知", businessType = "UPDATE")
    @PutMapping("/read/all")
    public Result markAllAsRead() {
        Long userId = SecurityUtils.getUserId();
        userNotificationService.markAllAsRead(userId);
        return Result.success();
    }

    @OperationLog(title = "用户通知", businessType = "DELETE")
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Long id) {
        Long userId = SecurityUtils.getUserId();
        UserNotification notification = userNotificationService.getById(id);
        if (notification == null || !notification.getUserId().equals(userId)) {
            return Result.error(Constants.CODE_602, "通知不存在或无权删除");
        }
        // isDeleted 是 @TableLogic 字段，updateById 会忽略它导致“返回成功但没删掉”，
        // 必须走逻辑删除接口 removeById。
        return userNotificationService.removeById(id) ? Result.success() : Result.error(Constants.CODE_602, "通知不存在或无权删除");
    }
}
