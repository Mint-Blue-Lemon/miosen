package com.eighteenChen.service.social;

import cn.hutool.core.util.StrUtil;
import com.eighteenChen.AuthEntity.social.UserSocial;
import com.eighteenChen.AuthEntity.vo.SocialUserProfile;
import com.eighteenChen.UserEntity.User;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.mapper.UserSocialMapper;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;

@Service
public class SocialBindingService {

    private final UserSocialMapper userSocialMapper;

    public SocialBindingService(UserSocialMapper userSocialMapper) {
        this.userSocialMapper = userSocialMapper;
    }

    public UserSocial findByProviderIdentity(String providerType, String providerUserId) {
        return userSocialMapper.selectByProviderTypeAndProviderUserId(providerType, providerUserId);
    }

    public void bindUser(Long userId, SocialUserProfile profile, String ip) {
        UserSocial existed = userSocialMapper.selectByProviderTypeAndProviderUserId(profile.getProviderType(), profile.getProviderUserId());
        if (existed != null) {
            boolean active = Integer.valueOf(1).equals(existed.getBindStatus());
            if (active && existed.getUserId() != null && !existed.getUserId().equals(userId)) {
                throw new ValidationException(Constants.CODE_600, "该第三方账号已绑定其他用户");
            }
            existed.setUserId(userId);
            existed.setUnionId(profile.getUnionId());
            existed.setOpenId(profile.getOpenId());
            existed.setNickname(profile.getNickname());
            existed.setAvatarUrl(profile.getAvatarUrl());
            existed.setEmail(profile.getEmail());
            existed.setMobile(profile.getMobile());
            existed.setRawProfile(profile.getRawProfileJson());
            existed.setBindStatus(1);
            existed.setBindTime(new Date());
            existed.setLastLoginTime(new Date());
            existed.setLastLoginIp(ip);
            userSocialMapper.updateById(existed);
            return;
        }

        UserSocial userSocial = new UserSocial();
        userSocial.setUserId(userId);
        userSocial.setProviderType(profile.getProviderType());
        userSocial.setProviderUserId(profile.getProviderUserId());
        userSocial.setUnionId(profile.getUnionId());
        userSocial.setOpenId(profile.getOpenId());
        userSocial.setNickname(profile.getNickname());
        userSocial.setAvatarUrl(profile.getAvatarUrl());
        userSocial.setEmail(profile.getEmail());
        userSocial.setMobile(profile.getMobile());
        userSocial.setRawProfile(profile.getRawProfileJson());
        userSocial.setBindStatus(1);
        userSocial.setBindTime(new Date());
        userSocial.setLastLoginTime(new Date());
        userSocial.setLastLoginIp(ip);
        userSocialMapper.insert(userSocial);
    }

    public void updateLastLoginInfo(Long id, String ip) {
        UserSocial userSocial = new UserSocial();
        userSocial.setId(id);
        userSocial.setLastLoginTime(new Date());
        userSocial.setLastLoginIp(ip);
        userSocialMapper.updateById(userSocial);
    }

    public List<UserSocial> listByUserId(Long userId) {
        return userSocialMapper.selectByUserId(userId);
    }

    public void unbindByUserIdAndProviderType(User user, String providerType) {
        List<UserSocial> bindings = userSocialMapper.selectByUserId(user.getId());
        long activeBindings = bindings.stream().filter(item -> item.getBindStatus() != null && item.getBindStatus() == 1).count();
        boolean hasLocalPassword = StrUtil.isNotBlank(user.getPassword());
        if (activeBindings <= 1 && !hasLocalPassword) {
            throw new ValidationException(Constants.CODE_603, "当前账号未设置本地密码，不能解绑最后一个第三方登录方式");
        }
        for (UserSocial binding : bindings) {
            if (providerType.equalsIgnoreCase(binding.getProviderType()) && binding.getBindStatus() != null && binding.getBindStatus() == 1) {
                binding.setBindStatus(0);
                userSocialMapper.updateById(binding);
                return;
            }
        }
        throw new ValidationException(Constants.CODE_602, "未找到待解绑的第三方账号");
    }
}
