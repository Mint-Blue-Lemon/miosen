package com.eighteenChen.mapper;

import com.eighteenChen.UserEntity.UserDept;
import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Collection;
import java.util.List;

/**
 * 用户-部门关联Mapper
 */
@Mapper
public interface UserDeptMapper extends BaseMapperX<UserDept> {

    @InterceptorIgnore(dataPermission = "true")
    @Select({
            "<script>",
            "SELECT dept_id FROM sys_user_dept",
            "WHERE user_id = #{userId} AND is_deleted = 0",
            "<if test='tenantId != null'>AND tenant_id = #{tenantId}</if>",
            "</script>"
    })
    List<Long> selectDeptIdsByUserId(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    /**
     * 查询归属于指定部门集合的用户，供用户分页筛选使用。
     * 数据权限由外层 sys_user 查询继续执行，这里只负责读取关联关系。
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select({
            "<script>",
            "SELECT DISTINCT user_id FROM sys_user_dept",
            "WHERE is_deleted = 0",
            "<if test='tenantId != null'>AND tenant_id = #{tenantId}</if>",
            "AND dept_id IN",
            "<foreach collection='deptIds' item='deptId' open='(' separator=',' close=')'>",
            "#{deptId}",
            "</foreach>",
            "</script>"
    })
    List<Long> selectUserIdsByDeptIds(@Param("deptIds") Collection<Long> deptIds,
                                      @Param("tenantId") Long tenantId);

    @Delete({
            "<script>",
            "DELETE FROM sys_user_dept WHERE user_id = #{userId}",
            "<if test='tenantId != null'>AND tenant_id = #{tenantId}</if>",
            "</script>"
    })
    int deleteByUserId(@Param("userId") Long userId, @Param("tenantId") Long tenantId);

    default List<Long> selectDeptIdsByUserId(Long userId) {
        return selectDeptIdsByUserId(userId, TenantUtils.getTenantId());
    }

    default List<Long> selectUserIdsByDeptIds(Collection<Long> deptIds) {
        return selectUserIdsByDeptIds(deptIds, TenantUtils.getTenantId());
    }

    default int deleteByUserId(Long userId) {
        return deleteByUserId(userId, TenantUtils.getTenantId());
    }

    default long countByDeptId(Long deptId) {
        return selectCount(new LambdaQueryWrapperX<UserDept>()
                .eq(UserDept::getDeptId, deptId));
    }
}
