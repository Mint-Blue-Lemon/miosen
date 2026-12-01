package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.UserEntity.Dept;

import java.util.List;

/**
 * 部门服务接口
 */
public interface IDeptService extends IService<Dept> {

    /**
     * 查询部门树形结构
     */
    List<Dept> findDeptTree();

    /**
     * 查询指定部门的子部门
     */
    List<Dept> findChildren(Long deptId);

    /**
     * 新增或更新部门（自动维护祖级列表）
     */
    boolean saveOrUpdateWithAncestors(Dept dept);

    /**
     * 删除部门（校验是否有子部门或关联用户）
     */
    boolean removeDeptById(Long deptId);
}
