package com.eighteenChen.mapper;

import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.UserEntity.UserRole;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户-角色关联Mapper
 */
@Mapper
public interface UserRoleMapper extends BaseMapperX<UserRole> {

    @Select({
            "<script>",
            "SELECT role_id FROM sys_user_role",
            "WHERE user_id = #{userId} AND is_deleted = 0",
            "<if test='tenantId != null'>AND tenant_id = #{tenantId}</if>",
            "</script>"
    })
    List<Long> selectRoleIdsByUserId(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    @Select({
            "<script>",
            "SELECT r.flag FROM sys_role r",
            "INNER JOIN sys_user_role ur ON r.id = ur.role_id AND r.is_deleted = 0",
            "WHERE ur.user_id = #{userId} AND ur.is_deleted = 0",
            "AND r.flag IS NOT NULL AND r.flag != ''",
            "<if test='tenantId != null'>AND ur.tenant_id = #{tenantId} AND r.tenant_id = #{tenantId}</if>",
            "</script>"
    })
    List<String> selectRoleFlagsByUserId(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    @Delete({
            "<script>",
            "DELETE FROM sys_user_role WHERE user_id = #{userId}",
            "<if test='tenantId != null'>AND tenant_id = #{tenantId}</if>",
            "</script>"
    })
    int deleteByUserId(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    @Delete({
            "<script>",
            "DELETE FROM sys_user_role WHERE role_id = #{roleId}",
            "<if test='tenantId != null'>AND tenant_id = #{tenantId}</if>",
            "</script>"
    })
    int deleteByRoleId(@Param("roleId") Long roleId, @Param("tenantId") Long tenantId);

    /** 使用当前请求租户执行的便捷查询，跨租户任务必须显式传入租户 ID。 */
    default List<Long> selectRoleIdsByUserId(Long userId) {
        return selectRoleIdsByUserId(userId, TenantUtils.getTenantId());
    }

    default List<String> selectRoleFlagsByUserId(Long userId) {
        return selectRoleFlagsByUserId(userId, TenantUtils.getTenantId());
    }

    default int deleteByUserId(Long userId) {
        return deleteByUserId(userId, TenantUtils.getTenantId());
    }

    default int deleteByRoleId(Long roleId) {
        return deleteByRoleId(roleId, TenantUtils.getTenantId());
    }
}
