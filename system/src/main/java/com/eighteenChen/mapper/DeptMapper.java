package com.eighteenChen.mapper;

import com.eighteenChen.UserEntity.Dept;
import com.eighteenChen.framework.mybatis.mapper.BaseMapperX;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 部门Mapper
 */
@Mapper
public interface DeptMapper extends BaseMapperX<Dept> {

    /**
     * 查询指定部门及其所有后代部门 ID。
     *
     * <p>部门树的真实层级以 parent_id 为准，不能依赖可能因历史迁移而过期的 ancestors。
     * 路径字段只用于阻止脏数据形成循环递归。</p>
     */
    @InterceptorIgnore(dataPermission = "true")
    @Select({
            "WITH RECURSIVE dept_tree AS (",
            "    SELECT id, parent_id, CAST(id AS CHAR(2000)) AS path",
            "    FROM sys_dept",
            "    WHERE is_deleted = 0 AND id = #{deptId}",
            "    UNION ALL",
            "    SELECT child.id, child.parent_id, CONCAT(tree.path, ',', child.id)",
            "    FROM sys_dept child",
            "    INNER JOIN dept_tree tree ON child.parent_id = tree.id",
            "    WHERE child.is_deleted = 0 AND FIND_IN_SET(child.id, tree.path) = 0",
            ")",
            "SELECT id FROM dept_tree ORDER BY id"
    })
    List<Long> selectDescendantDeptIds(@Param("deptId") Long deptId);

    default List<Dept> selectAllOrdered() {
        return selectList(new LambdaQueryWrapperX<Dept>()
                .orderByAsc(Dept::getOrderNum));
    }

    default List<Dept> selectChildrenByParentId(Long parentId) {
        return selectList(new LambdaQueryWrapperX<Dept>()
                .eq(Dept::getParentId, parentId)
                .orderByAsc(Dept::getOrderNum));
    }

    // 仅在确认目标部门可见后检查依赖，租户过滤仍然生效。
    @InterceptorIgnore(dataPermission = "true")
    @Select("SELECT COUNT(*) FROM sys_dept WHERE parent_id = #{deptId} AND is_deleted = 0")
    long countChildrenForDeletion(@Param("deptId") Long deptId);
}
