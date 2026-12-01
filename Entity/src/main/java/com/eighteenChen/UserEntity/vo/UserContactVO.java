package com.eighteenChen.UserEntity.vo;

import lombok.Data;

@Data
public class UserContactVO {
    private Long id;
    private Long tenantId;
    private String username;
    private String nickname;
    private String email;
    private String phone;
}
