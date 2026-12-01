package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.UserEntity.UserMenu;

import java.util.List;

/**
 * 用户菜单额外授权服务
 */
public interface IUserMenuService extends IService<UserMenu> {

    /**
     * 查询用户的有效额外授权菜单
     */
    List<UserMenu> findValidByUserId(Long userId);

    /** 按指定租户查询用户的有效额外授权。 */
    List<UserMenu> findValidByUserId(Long userId, java.util.Date now, Long tenantId);

    /**
     * 查询用户的所有额外授权菜单
     */
    List<UserMenu> findByUserId(Long userId);

    /** 按指定租户查询用户的全部额外授权。 */
    List<UserMenu> findByUserId(Long userId, Long tenantId);

    /**
     * 批量保存用户菜单授权
     */
    void saveBatch(Long userId, List<UserMenu> userMenus);

    /** 按指定租户保存用户额外授权。 */
    void saveBatch(Long userId, Long tenantId, List<UserMenu> userMenus);
}
