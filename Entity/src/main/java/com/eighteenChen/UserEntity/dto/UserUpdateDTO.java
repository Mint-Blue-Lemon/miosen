package com.eighteenChen.UserEntity.dto;

import lombok.Data;

@Data
public class UserUpdateDTO {
    private Long id;
    /** 归属于哪个部门；新增/更新时用于维护 sys_user_dept 关联。 */
    private Long deptId;
    private Long tenantId;
    private String username;
    /** 新增用户时的初始密码，更新用户时忽略。 */
    private String password;
    private String nickname;
    private String role;
    private String email;
    private String phone;
    private Double totalPoints;
    private String gender;
    private String birthday;
    private String address;
    private String avatarUrl;
    private Long version;
}
