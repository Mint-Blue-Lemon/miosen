package com.eighteenChen.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eighteenChen.MessagingEntity.NotifyChannelAccount;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface NotifyChannelAccountMapper extends BaseMapperX<NotifyChannelAccount> {

    default List<NotifyChannelAccount> selectByChannel(String channel) {
        LambdaQueryWrapper<NotifyChannelAccount> wrapper = new LambdaQueryWrapper<NotifyChannelAccount>()
                .eq(NotifyChannelAccount::getIsDeleted, 0)
                .orderByDesc(NotifyChannelAccount::getIsDefault)
                .orderByAsc(NotifyChannelAccount::getId);
        if (channel != null && !channel.isBlank()) {
            wrapper.eq(NotifyChannelAccount::getChannel, channel);
        }
        return selectList(wrapper);
    }

    default NotifyChannelAccount selectDefault(String channel) {
        return selectOne(new LambdaQueryWrapper<NotifyChannelAccount>()
                .eq(NotifyChannelAccount::getChannel, channel)
                .eq(NotifyChannelAccount::getStatus, 0)
                .eq(NotifyChannelAccount::getIsDefault, 1)
                .eq(NotifyChannelAccount::getIsDeleted, 0)
                .last("LIMIT 1"));
    }
}
