package com.eighteenChen.mapper;

import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import com.eighteenChen.UserEntity.RoleMenu;

import java.util.List;

@Mapper
public interface RoleMenuMapper extends BaseMapperX<RoleMenu> {

    @Delete({
            "<script>",
            "DELETE FROM sys_role_menu WHERE role_id = #{roleId}",
            "<if test='tenantId != null'>AND tenant_id = #{tenantId}</if>",
            "</script>"
    })
    int deleteByRoleId(@Param("roleId") Integer roleId, @Param("tenantId") Long tenantId);

    @Select({
            "<script>",
            "SELECT menu_id FROM sys_role_menu",
            "WHERE role_id = #{roleId} AND is_deleted = 0",
            "<if test='tenantId != null'>AND tenant_id = #{tenantId}</if>",
            "</script>"
    })
    List<Integer> selectByRoleId(@Param("roleId") Integer roleId, @Param("tenantId") Long tenantId);

    default int deleteByRoleId(Integer roleId) {
        return deleteByRoleId(roleId, TenantUtils.getTenantId());
    }

    default List<Integer> selectByRoleId(Integer roleId) {
        return selectByRoleId(roleId, TenantUtils.getTenantId());
    }

}
