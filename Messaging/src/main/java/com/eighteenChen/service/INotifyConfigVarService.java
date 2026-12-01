package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.MessagingEntity.NotifyConfigVar;

import java.util.List;

public interface INotifyConfigVarService extends IService<NotifyConfigVar> {

    List<NotifyConfigVar> findByConfigId(Long configId);
}
