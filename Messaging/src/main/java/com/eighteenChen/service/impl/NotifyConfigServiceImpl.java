package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.MessagingEntity.NotifyChannelTemplate;
import com.eighteenChen.MessagingEntity.NotifyConfig;
import com.eighteenChen.MessagingEntity.NotifyConfigVar;
import com.eighteenChen.MessagingEntity.dto.NotifyConfigSaveDTO;
import com.eighteenChen.MessagingEntity.query.NotifyConfigQueryVO;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.mapper.NotifyChannelTemplateMapper;
import com.eighteenChen.mapper.NotifyConfigMapper;
import com.eighteenChen.mapper.NotifyConfigVarMapper;
import com.eighteenChen.service.INotifyConfigService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NotifyConfigServiceImpl extends ServiceImpl<NotifyConfigMapper, NotifyConfig> implements INotifyConfigService {

    private final NotifyConfigVarMapper configVarMapper;
    private final NotifyChannelTemplateMapper channelTemplateMapper;

    public NotifyConfigServiceImpl(NotifyConfigVarMapper configVarMapper,
                                   NotifyChannelTemplateMapper channelTemplateMapper) {
        this.configVarMapper = configVarMapper;
        this.channelTemplateMapper = channelTemplateMapper;
    }

    @Override
    public NotifyConfig findByCode(String code) {
        return baseMapper.selectActiveByCode(code);
    }

    @Override
    public boolean saveOrUpdateConfig(NotifyConfigSaveDTO request) {
        NotifyConfig config = BeanConvert.to(NotifyConfigSaveDTO.class, NotifyConfig.class, request);
        return saveOrUpdate(config);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteConfig(Long id) {
        if (id == null || getById(id) == null) {
            return false;
        }
        configVarMapper.delete(new LambdaQueryWrapper<NotifyConfigVar>()
                .eq(NotifyConfigVar::getConfigId, id));
        channelTemplateMapper.delete(new LambdaQueryWrapper<NotifyChannelTemplate>()
                .eq(NotifyChannelTemplate::getConfigId, id));
        return removeById(id);
    }

    @Override
    public List<NotifyConfig> listByBizType(String bizType) {
        return baseMapper.selectList(bizType);
    }

    @Override
    public Page<NotifyConfig> pageConfig(NotifyConfigQueryVO query) {
        return baseMapper.selectPage(query);
    }
}
