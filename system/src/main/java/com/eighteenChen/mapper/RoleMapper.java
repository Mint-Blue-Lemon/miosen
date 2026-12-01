package com.eighteenChen.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.eighteenChen.UserEntity.Role;
import com.eighteenChen.UserEntity.query.RoleQueryVO;
import com.eighteenChen.framework.common.pojo.PageResult;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * <p>
 *  Mapper 接口
 * </p>
 *
 * @author
 * @since
 */
@Mapper
public interface RoleMapper extends BaseMapperX<Role> {

    /** 仅加载当前账号已绑定的角色，不应用角色维护页面的部门范围；租户隔离仍生效。 */
    @InterceptorIgnore(dataPermission = "true")
    @Select({
            "<script>",
            "SELECT * FROM sys_role WHERE is_deleted = 0 AND id IN",
            "<foreach collection='roleIds' item='id' open='(' separator=',' close=')'>#{id}</foreach>",
            "</script>"
    })
    List<Role> selectAssignedRoles(@Param("roleIds") List<Long> roleIds);

    @Select("select id from sys_role where flag = #{flag}")
    Integer selectByFlag(@Param("flag") String flag);

    /** 统计仍在使用该角色的用户数（跨租户，用于删除前保护）。 */
    @Select("SELECT COUNT(1) FROM sys_user_role WHERE role_id = #{roleId} AND is_deleted = 0")
    int countUsersByRoleId(@Param("roleId") Long roleId);

    default Role selectByTenantIdAndFlag(Long tenantId, String flag) {
        return selectOne(new LambdaQueryWrapperX<Role>()
                .eq(Role::getTenantId, tenantId)
                .eq(Role::getFlag, flag)
                .eq(Role::getIsDeleted, 0)
                .last("LIMIT 1"));
    }

    default PageResult<Role> selectPage(RoleQueryVO reqVO) {
        return selectPage(reqVO, new LambdaQueryWrapperX<Role>()
                .likeIfPresent(Role::getName, reqVO.getName())
                .eqIfPresent(Role::getDeptId, reqVO.getDeptId())
                .orderByAsc(Role::getOrderNum)
                .orderByDesc(Role::getId));
    }

    default List<Role> selectList(String name, Long deptId) {
        return selectList(new LambdaQueryWrapperX<Role>()
                .likeIfPresent(Role::getName, name)
                .eqIfPresent(Role::getDeptId, deptId)
                .orderByAsc(Role::getOrderNum)
                .orderByDesc(Role::getId));
    }
}
