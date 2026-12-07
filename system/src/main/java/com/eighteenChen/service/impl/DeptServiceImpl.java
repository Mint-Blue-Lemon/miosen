package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.eighteenChen.framework.common.exception.NotFoundException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.UserEntity.Dept;
import com.eighteenChen.mapper.DeptMapper;
import com.eighteenChen.mapper.UserDeptMapper;
import com.eighteenChen.service.IDeptService;
import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.security.access.DataScopeAccess;
import com.eighteenChen.framework.security.context.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Objects;

/**
 * 部门服务实现类
 */
@Service
public class DeptServiceImpl extends ServiceImpl<DeptMapper, Dept> implements IDeptService {

    private final UserDeptMapper userDeptMapper;

    public DeptServiceImpl(UserDeptMapper userDeptMapper) {
        this.userDeptMapper = userDeptMapper;
    }

    @Override
    public List<Dept> findDeptTree() {
        List<Dept> allDepts = baseMapper.selectAllOrdered();
        if (allDepts == null || allDepts.isEmpty()) {
            return List.of();
        }

        // 数据权限可能只返回子公司及其下级部门，不能再假定总公司节点一定可见。
        Map<Long, Dept> deptMap = new HashMap<>();
        Map<Long, List<Dept>> childrenMap = new HashMap<>();
        for (Dept dept : allDepts) {
            if (dept != null && dept.getId() != null) {
                dept.setChildren(new ArrayList<>());
                deptMap.put(dept.getId(), dept);
                childrenMap.computeIfAbsent(dept.getParentId(), ignored -> new ArrayList<>()).add(dept);
            }
        }

        List<Dept> roots = new ArrayList<>();
        for (Dept dept : allDepts) {
            if (dept == null || dept.getId() == null) {
                continue;
            }
            Long parentId = dept.getParentId();
            if (parentId == null || parentId <= 0 || !deptMap.containsKey(parentId)) {
                roots.add(dept);
            }
        }

        Set<Long> visited = new HashSet<>();
        List<Dept> tree = new ArrayList<>();
        for (Dept root : roots) {
            if (visited.add(root.getId())) {
                attachChildren(root, childrenMap, visited);
                tree.add(root);
            }
        }

        // 防止异常祖级数据形成环，保证可见部门至少能以根节点返回。
        for (Dept dept : allDepts) {
            if (dept != null && dept.getId() != null && visited.add(dept.getId())) {
                attachChildren(dept, childrenMap, visited);
                tree.add(dept);
            }
        }
        return tree;
    }

    @Override
    public List<Dept> findChildren(Long deptId) {
        return baseMapper.selectChildrenByParentId(deptId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveOrUpdateWithAncestors(Dept dept) {
        Dept existing = dept.getId() == null ? null : getById(dept.getId());
        if (dept.getId() != null && existing == null) {
            throw new NotFoundException(Constants.CODE_602, "部门不存在或已删除");
        }
        long previousParentId = existing == null || existing.getParentId() == null ? 0L : existing.getParentId();
        long parentId = dept.getParentId() == null ? previousParentId : Math.max(0L, dept.getParentId());
        boolean parentChanged = existing != null && parentId != previousParentId;
        List<Long> subtreeIds = parentChanged ? baseMapper.selectDescendantDeptIds(dept.getId()) : List.of();
        if (Objects.equals(dept.getId(), parentId) || subtreeIds.contains(parentId)) {
            throw new ValidationException("上级部门不能选择自身或下级部门");
        }
        // 非平台管理员只能在可见组织范围内新增部门，禁止伪造根节点
        LoginUser operator = SecurityUtils.getCheckUser();
        if (operator != null && !DataScopeAccess.canAccessAllTenantData(operator)
                && (dept.getId() == null || parentChanged)
                && parentId == 0L) {
            throw new ForbiddenException("只能在自己可见的部门下新增子部门");
        }
        dept.setParentId(parentId);
        if (existing != null && !parentChanged) {
            // 可见部门的上级可能不在当前用户的数据范围内，未调整时保留原路径。
            dept.setAncestors(existing.getAncestors());
        } else if (parentId > 0) {
            Dept parent = getById(parentId);
            if (parent == null) {
                throw new NotFoundException(Constants.CODE_602, "父部门不存在");
            }
            if (existing != null && existing.getTenantId() != null && parent.getTenantId() != null
                    && !existing.getTenantId().equals(parent.getTenantId())) {
                throw new ValidationException("上级部门必须属于同一租户");
            }
            String parentAncestors = parent.getAncestors();
            dept.setAncestors((parentAncestors == null || parentAncestors.isBlank() ? "0" : parentAncestors) + "," + parent.getId());
        } else {
            dept.setAncestors("0");
        }
        if (dept.getAncestors() != null && dept.getAncestors().length() > 500) {
            throw new ValidationException("部门层级过深，请选择其他上级部门");
        }
        List<Dept> descendants = List.of();
        if (parentChanged && !subtreeIds.isEmpty()) {
            descendants = baseMapper.selectList(new LambdaQueryWrapper<Dept>().in(Dept::getId, subtreeIds));
            if (descendants.size() != subtreeIds.size()) {
                throw new ForbiddenException("无法读取完整的部门层级，不能调整上级部门");
            }
        }
        if (existing != null && dept.getVersion() == null) dept.setVersion(existing.getVersion());
        boolean clearCode = dept.getDeptCode() != null && dept.getDeptCode().isBlank();
        if (clearCode) dept.setDeptCode(null);
        boolean saved;
        if (existing == null) {
            saved = save(dept);
        } else if (clearCode && existing.getDeptCode() != null) {
            saved = update(dept, new LambdaUpdateWrapper<Dept>()
                    .eq(Dept::getId, dept.getId())
                    .set(Dept::getDeptCode, null));
        } else {
            saved = updateById(dept);
        }
        if (!saved) throw new ValidationException("部门已被修改或删除，请刷新后重试");
        if (parentChanged) updateDescendantAncestors(dept, descendants);
        return true;
    }

    private void updateDescendantAncestors(Dept root, List<Dept> subtree) {
        Map<Long, List<Dept>> children = new HashMap<>();
        for (Dept node : subtree) {
            if (!node.getId().equals(root.getId())) {
                children.computeIfAbsent(node.getParentId(), ignored -> new ArrayList<>()).add(node);
            }
        }
        ArrayDeque<Dept> pending = new ArrayDeque<>();
        pending.add(root);
        Set<Long> visited = new HashSet<>();
        visited.add(root.getId());
        while (!pending.isEmpty()) {
            Dept parent = pending.removeFirst();
            for (Dept child : children.getOrDefault(parent.getId(), List.of())) {
                if (!visited.add(child.getId())) throw new ValidationException("部门层级存在循环，请先修复组织结构");
                String ancestors = parent.getAncestors() + "," + parent.getId();
                if (ancestors.length() > 500) throw new ValidationException("部门层级过深，请选择其他上级部门");
                Dept patch = new Dept();
                patch.setId(child.getId());
                patch.setVersion(child.getVersion());
                patch.setAncestors(ancestors);
                if (!updateById(patch)) throw new ValidationException("下级部门已被修改，请刷新后重试");
                pending.add(patch);
            }
        }
        if (!subtree.isEmpty() && visited.size() != subtree.size()) {
            throw new ValidationException("部门层级不完整，请刷新后重试");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeDeptById(Long deptId) {
        if (getById(deptId) == null) {
            throw new NotFoundException(Constants.CODE_602, "部门不存在或已删除");
        }
        if (baseMapper.countChildrenForDeletion(deptId) > 0) {
            throw new ValidationException(Constants.CODE_603, "存在子部门，不允许删除");
        }
        if (userDeptMapper.countMembersForDeletion(deptId) > 0) {
            throw new ValidationException(Constants.CODE_603, "部门下存在用户，不允许删除");
        }
        if (!removeById(deptId)) {
            throw new ValidationException("部门未删除，请刷新后重试");
        }
        return true;
    }

    /**
     * 从内存索引构建部门树，避免递归查询数据库。
     */
    private void attachChildren(Dept parent, Map<Long, List<Dept>> childrenMap, Set<Long> visited) {
        for (Dept child : childrenMap.getOrDefault(parent.getId(), List.of())) {
            if (!visited.add(child.getId())) {
                continue;
            }
            parent.getChildren().add(child);
            attachChildren(child, childrenMap, visited);
        }
    }
}
