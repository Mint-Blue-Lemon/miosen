package com.eighteenChen.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eighteenChen.AuthEntity.social.SocialProvider;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface SocialProviderMapper extends BaseMapper<SocialProvider> {

    default SocialProvider selectByProviderType(String providerType) {
        return selectOne(new LambdaQueryWrapper<SocialProvider>()
                .eq(SocialProvider::getProviderType, providerType)
                .eq(SocialProvider::getIsDeleted, 0));
    }

    default List<SocialProvider> selectEnabledList() {
        return selectList(new LambdaQueryWrapper<SocialProvider>()
                .eq(SocialProvider::getStatus, 1)
                .eq(SocialProvider::getIsDeleted, 0)
                .orderByAsc(SocialProvider::getSortNum)
                .orderByAsc(SocialProvider::getId));
    }
}
