package com.eighteenChen.mapper;

import com.eighteenChen.UserEntity.User;
import com.eighteenChen.UserPasswordDTO;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Update;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author
 * @since
 */
@Mapper
public interface UserMapper extends BaseMapperX<User> {

    @Update("update sys_user set password = #{newPassword} where username = #{username} and password = #{password}")
    int updatePassword(UserPasswordDTO userPasswordDTO);

    default User selectByUsername(String username) {
        return selectOne(User::getUsername, username);
    }
}
