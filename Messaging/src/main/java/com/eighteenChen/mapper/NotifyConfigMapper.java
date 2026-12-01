package com.eighteenChen.mapper;

import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.MessagingEntity.NotifyConfig;
import com.eighteenChen.MessagingEntity.query.NotifyConfigQueryVO;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface NotifyConfigMapper extends BaseMapperX<NotifyConfig> {

    default NotifyConfig selectActiveByCode(String code) {
        return selectOne(new LambdaQueryWrapperX<NotifyConfig>()
                .eqIfPresent(NotifyConfig::getCode, code)
                .eq(NotifyConfig::getStatus, 0));
    }

    default List<NotifyConfig> selectList(String bizType) {
        return selectList(new LambdaQueryWrapperX<NotifyConfig>()
                .eqIfPresent(NotifyConfig::getBizType, bizType)
                .orderByDesc(NotifyConfig::getCreateTime));
    }

    default Page<NotifyConfig> selectPage(NotifyConfigQueryVO query) {
        LambdaQueryWrapper<NotifyConfig> wrapper = new LambdaQueryWrapperX<NotifyConfig>()
                .likeIfPresent(NotifyConfig::getName, query.getName())
                .eqIfPresent(NotifyConfig::getBizType, query.getBizType())
                .orderByDesc(NotifyConfig::getCreateTime);
        return selectPage(new Page<>(query.getPageNum(), query.getPageSize()), wrapper);
    }
}
