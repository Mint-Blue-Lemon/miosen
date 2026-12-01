package com.eighteenChen;

import com.baomidou.mybatisplus.annotation.TableId;
import lombok.*;

/**
 * 找回密码加密用户实体类
 */
@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@ToString
public class UserForgotPass {
    @TableId
    private Long id;

    private String username;

    private String email;

    private String phone;

    private String code;

    //验证类型(手机=1，邮箱=2)
    private Integer codeType;

}
