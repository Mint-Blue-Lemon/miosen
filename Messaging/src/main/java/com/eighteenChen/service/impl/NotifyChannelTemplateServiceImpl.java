package com.eighteenChen.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.MessagingEntity.NotifyChannelAccount;
import com.eighteenChen.MessagingEntity.NotifyChannelTemplate;
import com.eighteenChen.MessagingEntity.dto.NotifyChannelTemplateSaveDTO;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.mapper.NotifyChannelAccountMapper;
import com.eighteenChen.mapper.NotifyChannelTemplateMapper;
import com.eighteenChen.mapper.NotifyConfigMapper;
import com.eighteenChen.service.INotifyChannelTemplateService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class NotifyChannelTemplateServiceImpl
        extends ServiceImpl<NotifyChannelTemplateMapper, NotifyChannelTemplate>
        implements INotifyChannelTemplateService {

    private static final Set<String> CHANNELS = Set.of("site", "email", "sms");

    private final NotifyConfigMapper configMapper;
    private final NotifyChannelAccountMapper channelAccountMapper;

    public NotifyChannelTemplateServiceImpl(NotifyConfigMapper configMapper,
                                            NotifyChannelAccountMapper channelAccountMapper) {
        this.configMapper = configMapper;
        this.channelAccountMapper = channelAccountMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveTemplate(NotifyChannelTemplateSaveDTO request) {
        if (request.getConfigId() == null || configMapper.selectById(request.getConfigId()) == null) {
            throw new IllegalArgumentException("通知配置不存在");
        }
        String channel = normalize(request.getChannel());
        if (!CHANNELS.contains(channel)) {
            throw new IllegalArgumentException("通知渠道仅支持 site、email 或 sms");
        }
        if (Integer.valueOf(0).equals(request.getStatus())
                && StrUtil.hasBlank(request.getTitleTemplate(), request.getContentTemplate())) {
            throw new IllegalArgumentException("启用渠道模板前必须填写标题和内容");
        }
        if ("sms".equals(channel) && Integer.valueOf(0).equals(request.getStatus())
                && StrUtil.isBlank(request.getProviderTemplateCode())) {
            throw new IllegalArgumentException("启用短信模板前必须填写供应商模板编码");
        }

        Long accountId = "site".equals(channel) ? null : request.getChannelAccountId();
        if (accountId != null) {
            NotifyChannelAccount account = channelAccountMapper.selectById(accountId);
            if (account == null || !channel.equals(account.getChannel())) {
                throw new IllegalArgumentException("渠道模板绑定的账户不存在或渠道不匹配");
            }
        }

        NotifyChannelTemplate template = BeanConvert.to(
                NotifyChannelTemplateSaveDTO.class, NotifyChannelTemplate.class, request);
        template.setChannel(channel);
        template.setChannelAccountId(accountId);
        template.setStatus(request.getStatus() == null ? 1 : request.getStatus());
        if (template.getId() == null) {
            NotifyChannelTemplate existing = baseMapper.selectByConfigIdAndChannel(request.getConfigId(), channel);
            if (existing != null) {
                template.setId(existing.getId());
                template.setVersion(existing.getVersion());
            }
        } else if (getById(template.getId()) == null) {
            throw new IllegalArgumentException("通知渠道模板不存在");
        }
        return saveOrUpdate(template);
    }

    @Override
    public NotifyChannelTemplate findByConfigIdAndChannel(Long configId, String channel) {
        return baseMapper.selectActiveByConfigIdAndChannel(configId, channel);
    }

    @Override
    public List<NotifyChannelTemplate> findByConfigId(Long configId) {
        return baseMapper.selectByConfigId(configId);
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}
