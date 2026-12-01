package com.eighteenChen.UserEntity.dto;

import lombok.Data;

/**
 * 本人资料更新参数。
 *
 * <p>只包含个人中心/引导页允许本人修改的字段，刻意不包含 id、角色、部门、租户等
 * 管理与越权敏感项，避免与 {@link UserUpdateDTO} 的管理入口混用。</p>
 */
@Data
public class UserProfileUpdateDTO {
    private String nickname;
    private String email;
    private String phone;
    private String gender;
    private String birthday;
    private String address;
    private String avatarUrl;
}