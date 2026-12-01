package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.UserEntity.Role;
import com.eighteenChen.UserEntity.dto.RoleSaveDTO;
import com.eighteenChen.UserEntity.query.RoleQueryVO;
import com.eighteenChen.framework.common.pojo.PageResult;

import java.util.List;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author
 * @since
 */
public interface IRoleService extends IService<Role> {

    void setRoleMenu(Integer roleId, List<Integer> menuIds,Boolean linkage);

    List<Integer> getRoleMenu(Integer roleId);

    /**
     * 获取角色树形结构
     */
    List<Role> findRoleTree();

    boolean saveOrUpdateRole(RoleSaveDTO request);

    PageResult<Role> pageRole(RoleQueryVO query);
}
