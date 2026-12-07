package com.eighteenChen.framework.common.redis;

/**
 * Redis key 统一管理
 *
 * 用法：
 *   RedisKeys.user(1)                → "user:1"
 *   RedisKeys.userToken(1, "Win", "127.0.0.1") → "user:token:1:Win:127.0.0.1"
 *   RedisKeys.roleMenus("1:2")       → "cache:menu:role:1:2"
 */
public class RedisKeys {

    /**
     * 业务唯一性预留锁（防并发重复创建），scene 如 user:create / role:create
     */
    public static String bizLock(String scene, String key) {
        return "lock:biz:" + scene + ":" + key;
    }

    // ==================== 用户会话 ====================

    public static String user(Long userId) {
        return "user:" + userId;
    }

    public static String userToken(Long userId, String device, String ip) {
        return "user:token:" + userId + ":" + device + ":" + ip;
    }

    public static String userRefresh(String uuid) {
        return "user:refresh:" + uuid;
    }

    public static String userRefreshIndex(Long userId, String device, String ip) {
        return "user:refresh_index:" + userId + ":" + device + ":" + ip;
    }

    public static String userLoginValidate(String ip) {
        return "user:login:validate:" + ip;
    }

    /** 登录失败计数（按用户名），用于暴力破解限流 */
    public static String loginFail(String username) {
        return "security:login:fail:" + username;
    }

    /** 登录临时锁定标记（按用户名） */
    public static String loginLock(String username) {
        return "security:login:lock:" + username;
    }

    // ==================== 菜单缓存 ====================

    /** 系统菜单树 */
    public static final String SYS_MENU = "cache:menu:tree";

    /** 全局菜单缓存版本号（数据库迁移或菜单结构变更后触发登录用户懒刷新） */
    public static final String SYS_MENU_VERSION = "cache:menu:version:global";

    public static String menuCacheVersion() {
        return SYS_MENU_VERSION;
    }

    public static String roleMenus(String roleFlag) {
        return "cache:menu:role:" + roleFlag;
    }

    /** 按租户和角色 ID 生成角色菜单缓存键，避免不同租户的同名角色串权。 */
    public static String roleMenus(Long tenantId, Long roleId) {
        return roleMenus(roleIdentity(tenantId, roleId));
    }

    /** 角色菜单版本号（修改角色菜单时递增，用于无感刷新） */
    public static String roleMenuVersion(String roleFlag) {
        return "cache:menu:version:" + roleFlag;
    }

    /** 按租户和角色 ID 生成角色菜单版本键。 */
    public static String roleMenuVersion(Long tenantId, Long roleId) {
        return roleMenuVersion(roleIdentity(tenantId, roleId));
    }

    private static String roleIdentity(Long tenantId, Long roleId) {
        return (tenantId == null ? 0L : tenantId) + ":" + roleId;
    }

    // ==================== 第三方登录 ====================

    public static String socialState(String state) {
        return "social:state:" + state;
    }

    public static String socialLoginTicket(String ticket) {
        return "social:login:ticket:" + ticket;
    }

    public static String socialBindToken(String bindToken) {
        return "social:bind:" + bindToken;
    }

    public static String socialBindLock(String bindToken) {
        return "social:bind:lock:" + bindToken;
    }

    // ==================== 门户与业务系统单点交接 ====================

    /**
     * One-time handoff code used to carry an authenticated session between
     * the public portal origin and the admin application origin.
     */
    public static String authHandoff(String code) {
        return "auth:handoff:" + code;
    }

    // ==================== 配置缓存 ====================

    public static String sysConfig(String key) {
        return "cache:config:" + key;
    }

    // ==================== 验证码 ====================

    public static String codePhone(String phone) {
        return "code:phone:" + phone;
    }

    /** 同一手机号当日验证码发送次数（风控用）。 */
    public static String codePhoneDaily(String phone) {
        return "code:phone:daily:" + phone;
    }

    /** 同一手机号当前验证码的连续校验失败次数。 */
    public static String codePhoneAttempts(String phone) {
        return "code:phone:attempts:" + phone;
    }

    public static String codeImg(String ip, String device) {
        return "code:img:" + ip + ":" + device;
    }

    // ==================== Token 额度预占 ====================

    /** 租户当前 Token 周期的已用量和预占量。 */
    public static String tokenQuota(Long tenantId, long periodStartMillis) {
        return "ai:token:quota:" + tenantId + ":" + periodStartMillis;
    }

    /** 一次模型请求的 Token 预占明细，结算或释放后立即删除。 */
    public static String tokenReservation(String reservationId) {
        return "ai:token:reservation:" + reservationId;
    }

    /** 租户账号额度校验锁。 */
    public static String tenantAccountQuota(Long tenantId) {
        return "tenant:account:quota:" + tenantId;
    }

    /** 租户项目额度校验锁。 */
    /** 分片上传任务的临时归属信息。 */
    public static String fileChunkSession(String uploadId) {
        return "file:chunk:session:" + uploadId;
    }

}
