package com.eighteenChen.controller;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.eighteenChen.Common.Files;
import com.eighteenChen.LoginUser;
import com.eighteenChen.ManagementEntity.UploadConfig;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.framework.security.token.JwtAuthenticationToken;
import com.eighteenChen.mapper.FileMapper;
import com.eighteenChen.storage.FileStorageFactory;
import com.eighteenChen.storage.FileStorageStrategy;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

class FileStorageWriteTest {
    private FileMapper mapper;
    private FileStorageFactory factory;
    private FileController controller;

    @BeforeAll
    static void metadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new Configuration(), ""), Files.class);
    }

    @BeforeEach
    void setup() {
        mapper = mock(FileMapper.class);
        factory = mock(FileStorageFactory.class);
        controller = new FileController();
        ReflectionTestUtils.setField(controller, "fileMapper", mapper);
        ReflectionTestUtils.setField(controller, "fileStorageFactory", factory);
        ReflectionTestUtils.setField(controller, "redisUtils", mock(RedisUtils.class));
        ReflectionTestUtils.setField(controller, "tenantProperties", new TenantProperties());
        LoginUser user = new LoginUser();
        user.setId(1L);
        user.setRole("ROLE_ADMIN");
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(1L, "ROLE_ADMIN", null, user));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void failedSingleDeletionKeepsRecordForRetry() {
        when(mapper.selectOne(any(Wrapper.class))).thenReturn(file());
        doThrow(new IllegalStateException("storage unavailable")).when(factory).deleteBatch(any(), any());

        assertThatThrownBy(() -> controller.delete(3)).hasMessageContaining("storage unavailable");
        verify(mapper, never()).update(any(), any(Wrapper.class));
    }

    @Test
    void failedBatchDeletionDoesNotReportSuccess() {
        when(mapper.selectList(any(Wrapper.class))).thenReturn(List.of(file()));
        doThrow(new IllegalStateException("storage unavailable")).when(factory).deleteBatch(any(), any());

        assertThatThrownBy(() -> controller.deleteBatch(List.of(3))).hasMessageContaining("storage unavailable");
        verify(mapper, never()).update(any(), any(Wrapper.class));
    }

    @Test
    void builtinLocalFilesKeepTheirLocationAfterTheDefaultChanges(@TempDir Path root) throws Exception {
        FileStorageFactory storage = spy(new FileStorageFactory(root.toString()));
        FileStorageStrategy laterDefault = mock(FileStorageStrategy.class);
        doReturn(laterDefault).when(storage).getDefaultStrategy();
        Path original = root.resolve("original.txt");
        java.nio.file.Files.writeString(original, "original local object");

        storage.deleteBatch(null, List.of("/common/file/download/original.txt"));

        assertThat(original).doesNotExist();
        verifyNoInteractions(laterDefault);
    }

    @Test
    void uploadRecordUsesTheSameConfigAsItsPhysicalObject() throws Exception {
        UploadConfig chosen = new UploadConfig();
        chosen.setId(7L);
        UploadConfig changedDefault = new UploadConfig();
        changedDefault.setId(8L);
        when(factory.getDefaultConfig()).thenReturn(chosen, changedDefault);
        FileStorageStrategy strategy = mock(FileStorageStrategy.class);
        when(factory.getDefaultStrategy()).thenReturn(strategy);
        when(factory.getStrategy(chosen)).thenReturn(strategy);
        when(strategy.upload(any(), any(), any())).thenReturn("/common/file/download/upload.txt");

        assertThat(controller.upload(new MockMultipartFile("file", "test.txt", "text/plain", new byte[]{1})))
                .isEqualTo("/common/file/download/upload.txt");

        ArgumentCaptor<Files> record = ArgumentCaptor.forClass(Files.class);
        verify(mapper).insert(record.capture());
        assertThat(record.getValue().getStorageConfigId()).isEqualTo(7L);
        verify(factory).getStrategy(chosen);
        verify(factory, never()).getDefaultStrategy();
    }

    private Files file() {
        Files file = new Files();
        file.setId(3);
        file.setStorageConfigId(7L);
        file.setUrl("/common/file/download/test.txt");
        return file;
    }
}
