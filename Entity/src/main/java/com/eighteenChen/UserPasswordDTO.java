package com.eighteenChen;

import com.fasterxml.jackson.annotation.JsonProperty;


import lombok.Data;

@Data
public class UserPasswordDTO {
    /** 管理员重置密码时使用的用户ID。 */
    private Long id;

    private String username;

    /** 个人修改密码时的旧密码。 */
    private String oldPassword;

    private String password;

    private String newPassword;


    private String md5;
}
