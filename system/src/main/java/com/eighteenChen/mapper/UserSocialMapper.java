package com.eighteenChen.mapper;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.eighteenChen.AuthEntity.social.UserSocial;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface UserSocialMapper extends BaseMapper<UserSocial> {

    default UserSocial selectByProviderTypeAndProviderUserId(String providerType, String providerUserId) {
        return selectOne(new LambdaQueryWrapper<UserSocial>()
                .eq(UserSocial::getProviderType, providerType)
                .eq(UserSocial::getProviderUserId, providerUserId)
                .eq(UserSocial::getIsDeleted, 0)
                .last("LIMIT 1"));
    }

    default List<UserSocial> selectByUserId(Long userId) {
        return selectList(new LambdaQueryWrapper<UserSocial>()
                .eq(UserSocial::getUserId, userId)
                .eq(UserSocial::getBindStatus, 1)
                .eq(UserSocial::getIsDeleted, 0)
                .orderByDesc(UserSocial::getBindTime));
    }

    default long countByUserIdAndProviderType(Long userId, String providerType) {
        return selectCount(new LambdaQueryWrapper<UserSocial>()
                .eq(UserSocial::getUserId, userId)
                .eq(UserSocial::getProviderType, providerType)
                .eq(UserSocial::getBindStatus, 1)
                .eq(UserSocial::getIsDeleted, 0));
    }
}
