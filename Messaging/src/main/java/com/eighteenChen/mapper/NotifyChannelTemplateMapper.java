package com.eighteenChen.mapper;

import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.MessagingEntity.NotifyChannelTemplate;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface NotifyChannelTemplateMapper extends BaseMapperX<NotifyChannelTemplate> {

    default NotifyChannelTemplate selectByConfigIdAndChannel(Long configId, String channel) {
        return selectOne(new LambdaQueryWrapperX<NotifyChannelTemplate>()
                .eqIfPresent(NotifyChannelTemplate::getConfigId, configId)
                .eqIfPresent(NotifyChannelTemplate::getChannel, channel));
    }

    default NotifyChannelTemplate selectActiveByConfigIdAndChannel(Long configId, String channel) {
        return selectOne(new LambdaQueryWrapperX<NotifyChannelTemplate>()
                .eqIfPresent(NotifyChannelTemplate::getConfigId, configId)
                .eqIfPresent(NotifyChannelTemplate::getChannel, channel)
                .eq(NotifyChannelTemplate::getStatus, 0));
    }

    default List<NotifyChannelTemplate> selectByConfigId(Long configId) {
        return selectList(new LambdaQueryWrapperX<NotifyChannelTemplate>()
                .eqIfPresent(NotifyChannelTemplate::getConfigId, configId));
    }
}
