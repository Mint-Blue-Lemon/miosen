package com.eighteenChen.framework.web.service;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.eighteenChen.Common.Files;
import com.eighteenChen.mapper.FileMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class FileReferenceCleanupTest {
    private FileMapper mapper;
    private FileStorageCleanup storage;
    private FileReferenceService service;

    @BeforeAll
    static void metadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new Configuration(), ""), Files.class);
    }

    @BeforeEach
    void setup() {
        mapper = mock(FileMapper.class);
        storage = mock(FileStorageCleanup.class);
        service = new FileReferenceService();
        ReflectionTestUtils.setField(service, "fileMapper", mapper);
        ReflectionTestUtils.setField(service, "storageCleanup", storage);
        ReflectionTestUtils.setField(service, "gcStrategy", "immediate");
    }

    @Test
    void missingStorageDoesNotPretendFilesWereRemoved() {
        ReflectionTestUtils.setField(service, "storageCleanup", null);
        assertThat(service.cleanupOrphanFiles()).isZero();
        verifyNoInteractions(mapper);
    }

    @Test
    void failedPhysicalDeletionKeepsTheDatabaseRecordForRetry() {
        when(mapper.selectList(any(Wrapper.class))).thenReturn(List.of(file(1)));
        doThrow(new IllegalStateException("storage unavailable")).when(storage).deleteBatch(any(), any());
        assertThat(service.cleanupOrphanFiles()).isZero();
        verify(mapper, never()).update(any(Files.class), any(Wrapper.class));
    }

    @Test
    void deduplicatedOrphansUseTheExistingBatchStrategyOnce() {
        when(mapper.selectList(any(Wrapper.class))).thenReturn(List.of(file(1), file(2)));
        assertThat(service.cleanupOrphanFiles()).isEqualTo(2);
        verify(storage).deleteBatch(7L, List.of("/common/file/download/shared.txt"));
        verify(mapper).update(isNull(), any(Wrapper.class));
    }

    @Test
    void sharedObjectIsKeptWhileAnotherActiveRecordStillUsesIt() {
        when(mapper.selectList(any(Wrapper.class))).thenReturn(List.of(file(1)));
        when(mapper.selectCount(any(Wrapper.class))).thenReturn(1L);
        assertThat(service.cleanupOrphanFiles()).isEqualTo(1);
        verifyNoInteractions(storage);
        verify(mapper).update(isNull(), any(Wrapper.class));
    }

    private Files file(int id) {
        Files file = new Files();
        file.setId(id);
        file.setStorageConfigId(7L);
        file.setUrl("/common/file/download/shared.txt");
        return file;
    }
}
