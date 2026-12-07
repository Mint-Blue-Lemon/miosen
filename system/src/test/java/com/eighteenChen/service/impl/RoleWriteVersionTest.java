package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.eighteenChen.UserEntity.Role;
import com.eighteenChen.UserEntity.dto.RoleSaveDTO;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.mapper.RoleMapper;
import com.eighteenChen.mapper.RoleMenuMapper;
import com.eighteenChen.service.IMenuService;
import com.eighteenChen.service.MenuCacheInvalidator;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class RoleWriteVersionTest {
    private RoleMapper mapper;
    private RoleServiceImpl service;

    @BeforeAll
    static void initializeMetadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new Configuration(), ""), Role.class);
    }

    @BeforeEach
    void setUp() {
        mapper = mock(RoleMapper.class);
        service = spy(new RoleServiceImpl(mock(RoleMenuMapper.class), mock(IMenuService.class),
                mapper, mock(MenuCacheInvalidator.class)));
        doReturn(null).when(service).getOne(any(Wrapper.class), eq(false));
    }

    @Test
    void editingDeletedRoleCannotCreateItAgain() {
        assertThrows(ValidationException.class, () -> service.saveOrUpdateRole(request()));
        verify(service, never()).save(any(Role.class));
    }

    @Test
    void staleRoleUpdateIsRejected() {
        when(mapper.selectById(5)).thenReturn(existing());
        doReturn(false).when(service).updateById(any(Role.class));
        assertThrows(ValidationException.class, () -> service.saveOrUpdateRole(request()));
    }

    @Test
    void keepsVersionProvidedByTheEditor() {
        when(mapper.selectById(5)).thenReturn(existing());
        doReturn(true).when(service).updateById(any(Role.class));
        assertTrue(service.saveOrUpdateRole(request()));
        ArgumentCaptor<Role> writes = ArgumentCaptor.forClass(Role.class);
        verify(service).updateById(writes.capture());
        assertEquals(2L, writes.getValue().getVersion());
    }

    @Test
    void rejectsTheEntireDeleteBatchWhenOneRoleIsMissing() {
        when(mapper.selectById(5)).thenReturn(existing());

        ValidationException error = assertThrows(ValidationException.class,
                () -> service.removeByIds(List.of(5, 6)));

        assertEquals(Constants.CODE_602, error.getCode());
        verify(mapper, never()).deleteByIds(any());
    }

    @Test
    void rejectsNullRoleIdBeforeDeletingAnyRole() {
        when(mapper.selectById(5)).thenReturn(existing());

        ValidationException error = assertThrows(ValidationException.class,
                () -> service.removeByIds(Arrays.asList(5, null)));

        assertEquals(Constants.CODE_700, error.getCode());
        verify(mapper, never()).deleteByIds(any());
    }

    @Test
    void deletesEachSelectedRoleOnce() {
        when(mapper.selectById(5)).thenReturn(existing());
        when(mapper.deleteByIds(Set.of(5))).thenReturn(1);

        assertTrue(service.removeByIds(List.of(5, 5)));
        verify(mapper).deleteByIds(Set.of(5));
    }

    @Test
    void rejectsDeleteWhenAffectedRowsDoNotMatchSelection() {
        when(mapper.selectById(5)).thenReturn(existing());

        ValidationException error = assertThrows(ValidationException.class,
                () -> service.removeByIds(List.of(5)));

        assertEquals(Constants.CODE_602, error.getCode());
    }

    private Role existing() {
        Role role = new Role();
        role.setId(5);
        role.setFlag("ROLE_FINANCE");
        role.setVersion(3L);
        return role;
    }

    private RoleSaveDTO request() {
        RoleSaveDTO request = new RoleSaveDTO();
        request.setId(5);
        request.setName("财务");
        request.setFlag("ROLE_FINANCE");
        request.setDataScope(5);
        request.setVersion(2L);
        return request;
    }
}
