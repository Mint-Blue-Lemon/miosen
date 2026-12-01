package com.eighteenChen.framework.security.menu;

import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.RedisUtils;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 菜单权限版本校验。
 *
 * <p>角色或用户额外菜单发生变化后，系统会推进 Redis 中的菜单版本。
 * 已签发的 JWT 仍可能对应旧的 LoginUser 缓存，因此菜单保护接口在实际比对
 * 菜单前必须先确认版本一致。版本不一致时拒绝本次访问，前端调用
 * {@code /management/user/getUserMenus} 刷新菜单缓存后即可继续操作。</p>
 */
@Component
public class MenuPermissionVersionGuard {

    private final RedisUtils redisUtils;

    public MenuPermissionVersionGuard(RedisUtils redisUtils) {
        this.redisUtils = redisUtils;
    }

    /**
     * 确认当前登录态仍对应最新菜单版本。
     *
     * <p>Redis 尚未建立全局菜单版本键时兼容历史环境；一旦版本键存在，
     * 缺少快照的旧会话会被视为过期，不能继续使用旧菜单权限。</p>
     */
    public void requireCurrent(LoginUser loginUser) {
        if (loginUser == null) {
            return;
        }
        Long currentMenuVersion = readVersion(RedisKeys.menuCacheVersion());
        if (currentMenuVersion == null) {
            return;
        }
        if (!currentMenuVersion.equals(loginUser.getMenuCacheVersion())) {
            throw staleMenuException();
        }

        Map<String, Long> snapshots = loginUser.getMenuVersions();
        if (snapshots == null || snapshots.isEmpty()) {
            throw staleMenuException();
        }
        for (Map.Entry<String, Long> snapshot : snapshots.entrySet()) {
            if (snapshot.getKey() == null || snapshot.getKey().isBlank()) {
                throw staleMenuException();
            }
            Long currentRoleVersion = readVersion(RedisKeys.roleMenuVersion(snapshot.getKey()));
            long normalizedCurrentVersion = currentRoleVersion == null ? 0L : currentRoleVersion;
            long expectedVersion = snapshot.getValue() == null ? -1L : snapshot.getValue();
            if (normalizedCurrentVersion != expectedVersion) {
                throw staleMenuException();
            }
        }
    }

    private Long readVersion(String key) {
        try {
            String value = redisUtils.get(key);
            if (value == null || value.isBlank()) {
                return null;
            }
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new ForbiddenException("菜单权限版本异常，请刷新菜单后重试");
        } catch (Exception e) {
            throw new ForbiddenException("菜单权限暂不可用，请稍后重试");
        }
    }

    private ForbiddenException staleMenuException() {
        return new ForbiddenException("菜单权限已更新，请刷新菜单后重试");
    }
}
