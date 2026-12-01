package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.MessagingEntity.NotifyChannelTemplate;
import com.eighteenChen.MessagingEntity.dto.NotifyChannelTemplateSaveDTO;

import java.util.List;

public interface INotifyChannelTemplateService extends IService<NotifyChannelTemplate> {

    boolean saveTemplate(NotifyChannelTemplateSaveDTO request);

    NotifyChannelTemplate findByConfigIdAndChannel(Long configId, String channel);

    List<NotifyChannelTemplate> findByConfigId(Long configId);
}
