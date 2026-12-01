package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.MessagingEntity.NotifyConfigVar;
import com.eighteenChen.mapper.NotifyConfigVarMapper;
import com.eighteenChen.service.INotifyConfigVarService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class NotifyConfigVarServiceImpl extends ServiceImpl<NotifyConfigVarMapper, NotifyConfigVar> implements INotifyConfigVarService {

    @Override
    public List<NotifyConfigVar> findByConfigId(Long configId) {
        return baseMapper.selectByConfigId(configId);
    }
}
