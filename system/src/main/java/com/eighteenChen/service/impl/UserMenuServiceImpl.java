package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.UserEntity.UserMenu;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.mapper.UserMenuMapper;
import com.eighteenChen.service.IUserMenuService;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

/**
 * 用户菜单额外授权服务实现
 */
@Service
public class UserMenuServiceImpl extends ServiceImpl<UserMenuMapper, UserMenu> implements IUserMenuService {

    @Override
    public List<UserMenu> findValidByUserId(Long userId) {
        return findValidByUserId(userId, new Date(), TenantUtils.getTenantId());
    }

    @Override
    public List<UserMenu> findValidByUserId(Long userId, Date now, Long tenantId) {
        return baseMapper.selectValidByUserId(userId, now == null ? new Date() : now, tenantId);
    }

    @Override
    public List<UserMenu> findByUserId(Long userId) {
        return findByUserId(userId, TenantUtils.getTenantId());
    }

    @Override
    public List<UserMenu> findByUserId(Long userId, Long tenantId) {
        return baseMapper.selectByUserId(userId, tenantId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveBatch(Long userId, List<UserMenu> userMenus) {
        saveBatch(userId, TenantUtils.getTenantId(), userMenus);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveBatch(Long userId, Long tenantId, List<UserMenu> userMenus) {
        // 先删除原有授权
        baseMapper.deleteByUserId(userId, tenantId);
        // 批量插入新授权
        if (userMenus != null && !userMenus.isEmpty()) {
            for (UserMenu um : userMenus) {
                um.setUserId(userId);
                if (um.getTenantId() == null) {
                    um.setTenantId(tenantId);
                }
                if (um.getCreateTime() == null) {
                    um.setCreateTime(new Date());
                }
            }
            saveBatch(userMenus);
        }
    }
}
