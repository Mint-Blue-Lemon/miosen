package com.eighteenChen.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.MessagingEntity.NotifyConfig;
import com.eighteenChen.MessagingEntity.dto.NotifyConfigSaveDTO;
import com.eighteenChen.MessagingEntity.query.NotifyConfigQueryVO;

import java.util.List;

public interface INotifyConfigService extends IService<NotifyConfig> {

    NotifyConfig findByCode(String code);

    boolean saveOrUpdateConfig(NotifyConfigSaveDTO request);

    boolean deleteConfig(Long id);

    List<NotifyConfig> listByBizType(String bizType);

    Page<NotifyConfig> pageConfig(NotifyConfigQueryVO query);
}
