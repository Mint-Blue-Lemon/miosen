package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.eighteenChen.UserEntity.Role;
import com.eighteenChen.UserEntity.dto.RoleSaveDTO;
import com.eighteenChen.framework.common.exception.ValidationException;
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
