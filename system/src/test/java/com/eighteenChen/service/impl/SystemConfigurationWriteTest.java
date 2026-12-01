package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.eighteenChen.ManagementEntity.Config;
import com.eighteenChen.ManagementEntity.DictData;
import com.eighteenChen.ManagementEntity.DictType;
import com.eighteenChen.ManagementEntity.dto.ConfigSaveDTO;
import com.eighteenChen.ManagementEntity.dto.DictDataSaveDTO;
import com.eighteenChen.ManagementEntity.dto.DictTypeSaveDTO;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.mapper.ConfigMapper;
import com.eighteenChen.mapper.DictDataMapper;
import com.eighteenChen.mapper.DictTypeMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class SystemConfigurationWriteTest {
    private ConfigMapper configs;
    private DictTypeMapper types;
    private DictDataMapper entries;
    private ConfigServiceImpl configService;
    private DictTypeServiceImpl typeService;
    private DictDataServiceImpl dataService;

    @BeforeAll
    static void initializeMetadata() {
        for (Class<?> entity : new Class<?>[]{Config.class, DictType.class, DictData.class}) {
            TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new Configuration(), ""), entity);
        }
    }

    @BeforeEach
    void setUp() {
        configs = mock(ConfigMapper.class);
        types = mock(DictTypeMapper.class);
        entries = mock(DictDataMapper.class);
        configService = spy(new ConfigServiceImpl(mock(RedisUtils.class)));
        typeService = spy(new DictTypeServiceImpl(entries));
        dataService = spy(new DictDataServiceImpl(types));
        ReflectionTestUtils.setField(configService, "baseMapper", configs);
        ReflectionTestUtils.setField(typeService, "baseMapper", types);
        ReflectionTestUtils.setField(dataService, "baseMapper", entries);
    }

    @Test
    void creatingDuplicateConfigNeverOverwritesExistingRecord() {
        Config existing = config();
        when(configs.selectByKey("site.title")).thenReturn(existing);
        ConfigSaveDTO request = configRequest();
        request.setKey(" site.title ");
        assertThrows(ValidationException.class, () -> configService.saveOrUpdateConfig(request));
        verify(configService, never()).save(any(Config.class));
        verify(configService, never()).updateById(any(Config.class));
    }

    @Test
    void editingConfigCannotChangeItsKey() {
        doReturn(config()).when(configService).getById(5L);
        ConfigSaveDTO request = configRequest();
        request.setId(5L);
        request.setKey("other.key");
        assertThrows(ValidationException.class, () -> configService.saveOrUpdateConfig(request));
        verify(configService, never()).updateById(any(Config.class));
    }

    @Test
    void editingDeletedConfigDoesNotRecreateIt() {
        ConfigSaveDTO request = configRequest();
        request.setId(5L);
        assertThrows(ValidationException.class, () -> configService.saveOrUpdateConfig(request));
        verify(configService, never()).save(any(Config.class));
    }

    @Test
    void staleConfigUpdateFailsInsteadOfReturningSuccess() {
        doReturn(config()).when(configService).getById(5L);
        doReturn(false).when(configService).updateById(any(Config.class));
        ConfigSaveDTO request = configRequest();
        request.setId(5L);
        request.setVersion(1L);
        assertThrows(ValidationException.class, () -> configService.saveOrUpdateConfig(request));
    }

    @Test
    void configCanBeExplicitlyClearedWithoutLosingTheSubmittedVersion() {
        doReturn(config()).when(configService).getById(5L);
        doReturn(true).when(configService).updateById(any(Config.class));
        ConfigSaveDTO request = configRequest();
        request.setId(5L);
        request.setValue("");
        request.setVersion(2L);
        assertTrue(configService.saveOrUpdateConfig(request));
        ArgumentCaptor<Config> saved = ArgumentCaptor.forClass(Config.class);
        verify(configService).updateById(saved.capture());
        assertEquals("", saved.getValue().getValue());
        assertEquals(2L, saved.getValue().getVersion());
    }

    @Test
    void dictionaryTypeCodeCannotBeChanged() {
        DictType existing = new DictType();
        existing.setType("existing");
        doReturn(existing).when(typeService).getById(5L);
        DictTypeSaveDTO request = new DictTypeSaveDTO();
        request.setId(5L);
        request.setName("字典");
        request.setType("changed");
        assertThrows(ValidationException.class, () -> typeService.saveDictType(request));
        verify(typeService, never()).updateById(any(DictType.class));
    }

    @Test
    void populatedDictionaryTypeCannotBeDeleted() {
        DictType existing = new DictType();
        existing.setType("existing");
        doReturn(existing).when(typeService).getById(5L);
        when(entries.selectCount(any(Wrapper.class))).thenReturn(1L);
        assertThrows(ValidationException.class, () -> typeService.removeDictType(5L));
        verify(typeService, never()).removeById(5L);
    }

    @Test
    void entryCannotMoveBetweenDictionaryTypes() {
        DictData existing = new DictData();
        existing.setType("original");
        doReturn(existing).when(dataService).getById(5L);
        DictDataSaveDTO request = dataRequest();
        request.setId(5L);
        assertThrows(ValidationException.class, () -> dataService.saveDictData(request));
        verify(dataService, never()).updateById(any(DictData.class));
    }

    @Test
    void entryRequiresAnExistingDictionaryType() {
        assertThrows(ValidationException.class, () -> dataService.saveDictData(dataRequest()));
        verify(dataService, never()).save(any(DictData.class));
    }

    @Test
    void editingDeletedEntryDoesNotRecreateIt() {
        DictDataSaveDTO request = dataRequest();
        request.setId(5L);
        assertThrows(ValidationException.class, () -> dataService.saveDictData(request));
        verify(dataService, never()).save(any(DictData.class));
    }

    @Test
    void staleEntryUpdateFails() {
        DictData existing = new DictData();
        existing.setType("existing");
        doReturn(existing).when(dataService).getById(5L);
        when(types.selectOne(any(Wrapper.class))).thenReturn(new DictType());
        doReturn(false).when(dataService).updateById(any(DictData.class));
        DictDataSaveDTO request = dataRequest();
        request.setId(5L);
        assertThrows(ValidationException.class, () -> dataService.saveDictData(request));
    }

    @Test
    void entryWithChildrenCannotBeDeleted() {
        doReturn(new DictData()).when(dataService).getById(5L);
        when(entries.selectCount(any(Wrapper.class))).thenReturn(1L);
        assertThrows(ValidationException.class, () -> dataService.removeDictData(5L));
        verify(dataService, never()).removeById(5L);
    }

    private Config config() {
        Config existing = new Config();
        existing.setId(5L);
        existing.setKey("site.title");
        existing.setVersion(2L);
        return existing;
    }

    private ConfigSaveDTO configRequest() {
        ConfigSaveDTO request = new ConfigSaveDTO();
        request.setName("站点名称");
        request.setKey("site.title");
        return request;
    }

    private DictDataSaveDTO dataRequest() {
        DictDataSaveDTO request = new DictDataSaveDTO();
        request.setType("existing");
        request.setLabel("选项");
        request.setValue("0");
        request.setOrderNum(0);
        return request;
    }
}
