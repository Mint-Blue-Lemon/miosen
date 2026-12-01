package com.eighteenChen.mapper;

import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.UserEntity.RoleDept;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 角色-部门关联Mapper（数据权限）
 */
@Mapper
public interface RoleDeptMapper extends BaseMapperX<RoleDept> {

    @InterceptorIgnore(dataPermission = "true")
    @Select({
            "<script>",
            "SELECT dept_id FROM sys_role_dept",
            "WHERE role_id = #{roleId} AND is_deleted = 0",
            "<if test='tenantId != null'>AND tenant_id = #{tenantId}</if>",
            "</script>"
    })
    List<Long> selectDeptIdsByRoleId(@Param("roleId") Long roleId, @Param("tenantId") Long tenantId);

    default List<Long> selectDeptIdsByRoleId(Long roleId) {
        return selectDeptIdsByRoleId(roleId, TenantUtils.getTenantId());
    }
}
