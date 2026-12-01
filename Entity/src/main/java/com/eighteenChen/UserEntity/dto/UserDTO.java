package com.eighteenChen.UserEntity.dto;

import lombok.Data;

import java.util.Date;
import java.util.List;
import java.util.Map;

@Data
public class UserDTO {
    private Long id;
    private Long tenantId;
    private String username;
    private String nickname;
    private String email;
    private String phone;
    private String address;
    private String avatarUrl;
    private String role;
    private List<String> roleFlags;
    private List<Long> roleIds;
    private List<Long> deptIds;
    private String birthday;
    private double totalPoints;
    private String gender;
    private Boolean isRegister;
    private Long version;
    private Long createBy;
    private Date createTime;
    private Long updateBy;
    private Date updateTime;
    private Integer isDeleted;
    private Map<String, Object> params;
}
