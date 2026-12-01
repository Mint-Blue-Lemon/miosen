package com.eighteenChen.UserEntity;

import cn.hutool.core.annotation.Alias;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonProperty;



import lombok.Data;
import lombok.ToString;
import com.eighteenChen.BaseEntity;

import java.util.List;

/**
 * <p>
 *
 * </p>
 *
 * @author
 * @since
 */
@Data
@TableName("sys_user")
@ToString
public class User extends BaseEntity<User> {

    private static final long serialVersionUID = 1L;


    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    @Alias("用户名")
    private String username;


    @Alias("密码")
    // 密码哈希只允许写入（注册/导入），任何 JSON 响应都不得输出。
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;


    @Alias("昵称")
    private String nickname;


    @Alias("邮箱")
    private String email;


    @Alias("电话")
    private String phone;


    @Alias("地址")
    private String address;


    @Alias("头像")
    private String avatarUrl;


    @Alias("角色")
    private String role;

    /** 用户角色列表（非数据库字段，多角色支持） */
    @TableField(exist = false)
    private List<Role> roles;

    /** 用户角色标识列表（非数据库字段，如 ["ROLE_ADMIN","ROLE_USER"]） */
    @TableField(exist = false)
    private List<String> roleFlags;

    /** 用户角色ID列表（非数据库字段） */
    @TableField(exist = false)
    private List<Long> roleIds;

    /** 用户部门列表（非数据库字段，多部门支持） */
    @TableField(exist = false)
    private List<Dept> depts;

    /** 用户部门ID列表（非数据库字段） */
    @TableField(exist = false)
    private List<Long> deptIds;


    @Alias("生日")
    private String birthday;


    @Alias("总积分")
    private double totalPoints;


    @Alias("性别")
    private String gender;


    @Alias("是否激活")
    private Boolean isRegister;

    /**
     * 脱敏：密码哈希永不出现在任何对外响应中。
     * 说明：本项目 HTTP 序列化链（Spring Boot 4 / Jackson 3）不一定会处理 Jackson2 注解，
     * 因此所有返回 User 实体的接口都必须显式调用本方法。
     */
    public User withoutSecrets() {
        this.password = null;
        return this;
    }

}
