package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.eighteenChen.UserEntity.Dept;
import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.common.exception.NotFoundException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.mapper.DeptMapper;
import com.eighteenChen.mapper.UserDeptMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class DeptHierarchyWriteTest {
    private DeptMapper mapper;
    private UserDeptMapper userDeptMapper;
    private DeptServiceImpl service;

    @BeforeAll
    static void initializeMetadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new Configuration(), ""), Dept.class);
    }

    @BeforeEach
    void setUp() {
        mapper = mock(DeptMapper.class);
        userDeptMapper = mock(UserDeptMapper.class);
        service = spy(new DeptServiceImpl(userDeptMapper));
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
    }

    @Test
    void rejectsSelfAndDescendantParentsUsingActualParentRelations() {
        doReturn(dept(10L, 0L, "0")).when(service).getById(10L);
        when(mapper.selectDescendantDeptIds(10L)).thenReturn(List.of(10L, 11L));
        assertThrows(ValidationException.class, () -> service.saveOrUpdateWithAncestors(dept(10L, 10L, null)));
        assertThrows(ValidationException.class, () -> service.saveOrUpdateWithAncestors(dept(10L, 11L, null)));
        verify(service, never()).updateById(any(Dept.class));
    }

    @Test
    void movingDepartmentRebuildsAllDescendantPathsWithoutOverwritingOtherFields() {
        doReturn(dept(10L, 1L, "0,1")).when(service).getById(10L);
        doReturn(dept(20L, 0L, "0")).when(service).getById(20L);
        when(mapper.selectDescendantDeptIds(10L)).thenReturn(List.of(10L, 11L, 12L));
        when(mapper.selectList(any(Wrapper.class))).thenReturn(List.of(
                dept(10L, 1L, "0,1"), dept(12L, 11L, "stale"), dept(11L, 10L, "stale")));
        doReturn(true).when(service).updateById(any(Dept.class));

        assertTrue(service.saveOrUpdateWithAncestors(dept(10L, 20L, null)));
        ArgumentCaptor<Dept> writes = ArgumentCaptor.forClass(Dept.class);
        verify(service, times(3)).updateById(writes.capture());
        assertEquals(List.of("0,20", "0,20,10", "0,20,10,11"),
                writes.getAllValues().stream().map(Dept::getAncestors).toList());
        assertNull(writes.getAllValues().get(1).getName());
        assertNull(writes.getAllValues().get(1).getParentId());
        assertEquals(3L, writes.getAllValues().get(1).getVersion());
    }

    @Test
    void editingDeletedDepartmentDoesNotRecreateIt() {
        assertThrows(NotFoundException.class, () -> service.saveOrUpdateWithAncestors(dept(10L, 0L, null)));
        verify(service, never()).save(any(Dept.class));
    }

    @Test
    void staleVersionFailsBeforeWritingDescendants() {
        doReturn(dept(10L, 0L, "0")).when(service).getById(10L);
        doReturn(false).when(service).updateById(any(Dept.class));
        assertThrows(ValidationException.class, () -> service.saveOrUpdateWithAncestors(dept(10L, 0L, null)));
    }

    @Test
    void editingWithoutReparentingPreservesPathEvenWhenParentIsOutOfScope() {
        doReturn(dept(10L, 1L, "0,1")).when(service).getById(10L);
        doReturn(true).when(service).updateById(any(Dept.class));

        Dept patch = dept(10L, 1L, "client-supplied");
        assertTrue(service.saveOrUpdateWithAncestors(patch));
        assertEquals("0,1", patch.getAncestors());
        verify(service, never()).getById(1L);
        verify(mapper, never()).selectDescendantDeptIds(10L);
    }

    @Test
    void omittedParentDoesNotMoveExistingDepartment() {
        doReturn(dept(10L, 1L, "0,1")).when(service).getById(10L);
        doReturn(true).when(service).updateById(any(Dept.class));

        Dept patch = dept(10L, null, null);
        assertTrue(service.saveOrUpdateWithAncestors(patch));
        assertEquals(1L, patch.getParentId());
    }

    @Test
    void movingToAnUnavailableParentIsStillRejected() {
        doReturn(dept(10L, 1L, "0,1")).when(service).getById(10L);
        when(mapper.selectDescendantDeptIds(10L)).thenReturn(List.of(10L));

        assertThrows(NotFoundException.class, () -> service.saveOrUpdateWithAncestors(dept(10L, 20L, null)));
        verify(service, never()).updateById(any(Dept.class));
    }

    @Test
    void unavailableDepartmentIsRejectedBeforeCheckingDependencies() {
        assertThrows(NotFoundException.class, () -> service.removeDeptById(10L));
        verify(mapper, never()).countChildrenForDeletion(10L);
        verifyNoInteractions(userDeptMapper);
    }

    @Test
    void departmentWithChildrenCannotBeDeleted() {
        doReturn(dept(10L, 1L, "0,1")).when(service).getById(10L);
        when(mapper.countChildrenForDeletion(10L)).thenReturn(1L);

        assertThrows(ValidationException.class, () -> service.removeDeptById(10L));
        verify(service, never()).removeById(10L);
    }

    @Test
    void departmentWithMembersCannotBeDeleted() {
        doReturn(dept(10L, 1L, "0,1")).when(service).getById(10L);
        when(userDeptMapper.countMembersForDeletion(10L)).thenReturn(1L);

        assertThrows(ValidationException.class, () -> service.removeDeptById(10L));
        verify(service, never()).removeById(10L);
    }

    @Test
    void leafDeletionMustActuallyAffectARow() {
        doReturn(dept(10L, 1L, "0,1")).when(service).getById(10L);
        doReturn(true, false).when(service).removeById(10L);

        assertTrue(service.removeDeptById(10L));
        assertThrows(ValidationException.class, () -> service.removeDeptById(10L));
    }

    @Test
    void incompleteVisibleSubtreeCannotBeMoved() {
        doReturn(dept(10L, 1L, "0,1")).when(service).getById(10L);
        when(mapper.selectDescendantDeptIds(10L)).thenReturn(List.of(10L, 11L));
        when(mapper.selectList(any(Wrapper.class))).thenReturn(List.of(dept(10L, 1L, "0,1")));
        assertThrows(ForbiddenException.class, () -> service.saveOrUpdateWithAncestors(dept(10L, 0L, null)));
        verify(service, never()).updateById(any(Dept.class));
    }

    @Test
    void cannotMoveDepartmentToAnotherTenant() {
        Dept existing = dept(10L, 1L, "0,1");
        existing.setTenantId(1L);
        Dept parent = dept(20L, 0L, "0");
        parent.setTenantId(2L);
        doReturn(existing).when(service).getById(10L);
        doReturn(parent).when(service).getById(20L);
        when(mapper.selectDescendantDeptIds(10L)).thenReturn(List.of(10L));
        assertThrows(ValidationException.class, () -> service.saveOrUpdateWithAncestors(dept(10L, 20L, null)));
    }

    private Dept dept(Long id, Long parentId, String ancestors) {
        Dept result = new Dept();
        result.setId(id);
        result.setParentId(parentId);
        result.setAncestors(ancestors);
        result.setVersion(3L);
        return result;
    }
}
