package com.eighteenChen.UserEntity.dto;

import lombok.Data;

import java.util.Date;

@Data
public class UserMenuSaveDTO {
    private Long id;
    private Long userId;
    private Long menuId;
    private String authorizationType;
    private Date startTime;
    private Date endTime;
    private String remark;
}
