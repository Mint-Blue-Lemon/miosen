package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.extern.slf4j.Slf4j;
import com.eighteenChen.LogEntity.LoginLog;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.mapper.LoginLogMapper;
import com.eighteenChen.service.LoginLogService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class LoginLogServiceImpl extends ServiceImpl<LoginLogMapper, LoginLog> implements LoginLogService {
    @Override
    public boolean saveOrUpdateLog(LoginLog loginLog) {
        Long tenantId = TenantUtils.getTenantId();
        if (loginLog.getId() == null && tenantId != null) {
            loginLog.setTenantId(tenantId);
        }
        return saveOrUpdate(loginLog);
    }

    @Override
    public LoginLog getOneLog(String username, String ip) {
        LambdaQueryWrapper<LoginLog> queryWrapper=new LambdaQueryWrapper<>();
        queryWrapper.eq(LoginLog::getUsername,username);
        queryWrapper.eq(LoginLog::getIp,ip);
        Long tenantId = TenantUtils.getTenantId();
        queryWrapper.eq(tenantId != null, LoginLog::getTenantId, tenantId);
        LoginLog one = null;
        List<LoginLog> list = list(queryWrapper);
        if (list.size() > 0) {
            LoginLog loginLog;
            for (int i = 0; i < list.size(); i++) {
                loginLog = list.get(i);
                String platform = loginLog.getPlatform();
                if (platform.equals("后台管理系统")) {
                    return loginLog;
                }
            }
            one = list.get(0);
        }
        return one;
    }
}
