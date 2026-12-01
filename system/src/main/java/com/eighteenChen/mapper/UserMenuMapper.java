package com.eighteenChen.mapper;

import com.eighteenChen.UserEntity.UserMenu;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import org.apache.ibatis.annotations.Mapper;

import java.util.Date;
import java.util.List;

/**
 * 用户菜单额外授权Mapper
 */
@Mapper
public interface UserMenuMapper extends BaseMapperX<UserMenu> {

    default List<UserMenu> selectByUserId(Long userId) {
        return selectByUserId(userId, TenantUtils.getTenantId());
    }

    /**
     * 按指定租户读取用户额外授权。跨租户任务必须显式传入租户 ID。
     */
    default List<UserMenu> selectByUserId(Long userId, Long tenantId) {
        return selectList(new LambdaQueryWrapperX<UserMenu>()
                .eq(UserMenu::getUserId, userId)
                .eqIfPresent(UserMenu::getTenantId, tenantId));
    }

    default List<UserMenu> selectValidByUserId(Long userId, Date now) {
        return selectValidByUserId(userId, now, TenantUtils.getTenantId());
    }

    /**
     * 按指定租户读取当前有效的用户额外授权。
     */
    default List<UserMenu> selectValidByUserId(Long userId, Date now, Long tenantId) {
        return selectList(new LambdaQueryWrapperX<UserMenu>()
                .eq(UserMenu::getUserId, userId)
                .eqIfPresent(UserMenu::getTenantId, tenantId)
                .and(w -> w.isNull(UserMenu::getStartTime).or().le(UserMenu::getStartTime, now))
                .and(w -> w.isNull(UserMenu::getEndTime).or().ge(UserMenu::getEndTime, now)));
    }

    default int deleteByUserId(Long userId) {
        return deleteByUserId(userId, TenantUtils.getTenantId());
    }

    /**
     * 按指定租户删除用户额外授权，防止同一用户 ID 的脏数据误删其他租户记录。
     */
    default int deleteByUserId(Long userId, Long tenantId) {
        return delete(new LambdaQueryWrapperX<UserMenu>()
                .eq(UserMenu::getUserId, userId)
                .eqIfPresent(UserMenu::getTenantId, tenantId));
    }
}
