package com.eighteenChen.LogEntity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import com.eighteenChen.BaseEntity;

@Data
@TableName("login_log")
public class LoginLog extends BaseEntity<LoginLog> {

    @TableId(type = IdType.AUTO)
    private Integer id;

    private String username;

    private String ip;

    private String device;

    private String platform;

    private Integer power;

    private String modificationTime;
}
