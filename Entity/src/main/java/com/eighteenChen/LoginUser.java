package com.eighteenChen;

import cn.hutool.core.annotation.Alias;
import com.baomidou.mybatisplus.annotation.TableField;

import lombok.Data;
import lombok.ToString;
import com.eighteenChen.UserEntity.Menu;
import com.eighteenChen.UserEntity.User;

import java.util.List;
import java.util.Map;

/**
 * 接收前端登录的数据
 */
@Data
@ToString
public class LoginUser extends User {

    /** 租户名称（非数据库字段，登录时由 TenantService 回填） */
    @TableField(exist = false)
    private String tenantName;

    /** 登录时使用的租户编码，不直接暴露数据库租户 ID。 */
    @TableField(exist = false)
    private String tenantCode;

    /**
     * 验证码
     * 不返回
     */
    private String code;

    private Integer codeType = 0;

    @TableField(exist = false)
    @ToString.Exclude
    private String captchaId;

    @TableField(exist = false)
    @ToString.Exclude
    private String captchaCode;


    @Alias("设备类型")
    private String Device;


    @Alias("设备ip")
    private String ip;

    /**
     * 登录地点
     */
    private String loginLocation;

    /**
     * 登录经纬度（格式：纬度,经度）
     */
    private String location;

    /**
     * 浏览器类型
     */
    private String browser;

    private String token;
    private List<Menu> menus;

    /**
     * 登录时的角色菜单版本快照（key=roleFlag, value=version）
     * 用于 getUserMenus() 时检测菜单是否需要刷新
     */
    private Map<String, Long> menuVersions;

    /**
     * 登录时的全局菜单缓存版本快照，用于识别数据库迁移等非接口写入的菜单变更。
     */
    @TableField(exist = false)
    private Long menuCacheVersion;

}
