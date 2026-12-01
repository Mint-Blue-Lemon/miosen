package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.LoginUser;
import com.eighteenChen.LoginVO;
import com.eighteenChen.UserMenuVO;
import com.eighteenChen.UserEntity.User;
import com.eighteenChen.UserEntity.dto.UserDTO;
import com.eighteenChen.UserEntity.dto.UserProfileUpdateDTO;
import com.eighteenChen.UserEntity.dto.UserUpdateDTO;
import com.eighteenChen.UserEntity.query.UserQueryVO;
import com.eighteenChen.UserPasswordDTO;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author
 * @since
 */
public interface IUserService extends IService<User> {

    LoginVO login(LoginUser loginUser);

    void updatePassword(UserPasswordDTO userPasswordDTO);

    /** 管理员重置指定用户密码。 */
    void resetPassword(Long userId, String newPassword);

    /** 按当前操作者的租户和平台权限读取用户，禁止直接绕过租户边界。 */
    User getAccessibleUser(Long userId);

    /** 用户详情（含部门关联），供管理端详情接口回显。 */
    UserDTO getAccessibleUserDetail(Long userId);

    Page<UserDTO> findPage(UserQueryVO query);

    UserMenuVO getUserMenus();

    LoginUser getLoginUserFromRedis(Long userId);

    User validateLocalAccount(String username, String password, Long tenantId);

    User createSocialUser(User user);

    /** 保存后台管理创建或编辑的用户，新增和更新使用同一条受控入口。 */
    boolean saveManagedUser(UserUpdateDTO request);

    /** 本人更新个人资料，只允许修改昵称/联系方式/头像等非权限字段。 */
    boolean updateSelfProfile(UserProfileUpdateDTO request);

    /** 导入后台用户，返回实际创建数量。 */
    int createImportedUsers(List<User> users, Long requestedTenantId);
}
