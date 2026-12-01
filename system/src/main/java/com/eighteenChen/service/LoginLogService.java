package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.LogEntity.LoginLog;

public interface LoginLogService extends IService<LoginLog> {
    boolean saveOrUpdateLog(LoginLog loginLog);

    LoginLog getOneLog(String username, String ip);
}
