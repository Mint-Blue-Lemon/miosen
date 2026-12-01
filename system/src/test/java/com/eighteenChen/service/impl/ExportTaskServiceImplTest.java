package com.eighteenChen.service.impl;

import cn.hutool.poi.excel.ExcelReader;
import cn.hutool.poi.excel.ExcelUtil;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.LoginUser;
import com.eighteenChen.ManagementEntity.ExportTask;
import com.eighteenChen.UserEntity.dto.UserDTO;
import com.eighteenChen.UserEntity.query.UserQueryVO;
import com.eighteenChen.framework.common.exception.ServiceException;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.security.token.JwtAuthenticationToken;
import com.eighteenChen.mapper.ExportTaskMapper;
import com.eighteenChen.service.IUserService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ExportTaskServiceImplTest {

    @TempDir
    Path exportDir;

    @BeforeAll
    static void initializeMybatisMetadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new Configuration(), ""), ExportTask.class);
    }

    @AfterEach
    void clearContexts() {
        SecurityContextHolder.clearContext();
        TenantUtils.clear();
    }

    @Test
    void restoresRequesterContextOnlyForExportExecution() throws Exception {
        LoginUser operator = new LoginUser();
        operator.setId(9L);
        operator.setUsername("operator");
        SecurityContext requestContext = SecurityContextHolder.createEmptyContext();
        requestContext.setAuthentication(new JwtAuthenticationToken(9L, "ROLE_USER", null, operator));
        SecurityContextHolder.setContext(requestContext);
        TenantUtils.setTenantId(23L);

        Runnable export = ExportTaskServiceImpl.captureRequestContext(() -> {
            assertEquals(9L, SecurityUtils.getUserId());
            assertEquals(23L, TenantUtils.getTenantId());
        });
        SecurityContextHolder.clearContext();
        TenantUtils.clear();

        FutureTask<Void> worker = new FutureTask<>(() -> {
            export.run();
            assertNull(SecurityContextHolder.getContext().getAuthentication());
            assertNull(TenantUtils.getTenantId());
            return null;
        });
        new Thread(worker).start();
        worker.get(5, TimeUnit.SECONDS);
    }

    @Test
    void exportsFilteredPagesWithOneHeaderAndNoPassword() {
        IUserService users = mock(IUserService.class);
        ExportTaskServiceImpl service = exportService(users);
        List<String> observedQueries = new ArrayList<>();

        List<UserDTO> firstUsers = IntStream.rangeClosed(1, 500)
                .mapToObj(this::user)
                .toList();
        Page<UserDTO> first = new Page<>(1, 500, 501);
        first.setRecords(firstUsers);
        Page<UserDTO> second = new Page<>(2, 500, 501);
        second.setRecords(List.of(user(501)));
        when(users.findPage(any())).thenAnswer(invocation -> {
            UserQueryVO query = invocation.getArgument(0);
            observedQueries.add(query.getPageNum() + ":" + query.getPageSize() + ":"
                    + query.getTenantId() + ":" + query.getDeptId() + ":" + query.getUsername());
            return query.getPageNum() == 1 ? first : second;
        });

        ExportTask task = new ExportTask();
        task.setId(42L);
        task.setQueryParams("{\"tenantId\":23,\"deptId\":11,\"username\":\"tenant-user\"}");
        service.exportUsers(task);

        assertEquals(List.of("1:500:23:11:tenant-user", "2:500:23:11:tenant-user"), observedQueries);
        assertEquals("completed", task.getStatus());
        assertEquals(501L, task.getProcessedRows());
        try (ExcelReader reader = ExcelUtil.getReader(exportDir.resolve(task.getFileName()).toFile())) {
            List<List<Object>> rows = reader.read();
            assertEquals(502, rows.size());
            assertTrue(rows.get(0).contains("用户名"));
            assertFalse(rows.get(0).contains("password"));
            assertTrue(rows.get(501).contains("user501"));
        }
    }

    @Test
    void createsHeaderForAnEmptyAuthorizedResult() {
        IUserService users = mock(IUserService.class);
        ExportTaskServiceImpl service = exportService(users);
        Page<UserDTO> empty = new Page<>(1, 500, 0);
        empty.setRecords(List.of());
        when(users.findPage(any())).thenReturn(empty);

        ExportTask task = new ExportTask();
        task.setId(43L);
        service.exportUsers(task);

        assertEquals("completed", task.getStatus());
        assertEquals(0L, task.getProcessedRows());
        try (ExcelReader reader = ExcelUtil.getReader(exportDir.resolve(task.getFileName()).toFile())) {
            List<List<Object>> rows = reader.read();
            assertEquals(1, rows.size());
            assertTrue(rows.get(0).contains("用户名"));
        }
    }

    @Test
    void cancellationAfterWritingDoesNotPublishOrRetainFile() {
        IUserService users = mock(IUserService.class);
        ExportTaskMapper mapper = mock(ExportTaskMapper.class);
        ExportTaskServiceImpl service = exportService(users, mapper);
        Page<UserDTO> page = new Page<>(1, 500, 1);
        page.setRecords(List.of(user(1)));
        when(users.findPage(any())).thenReturn(page);
        when(mapper.update(isNull(), any())).thenReturn(1, 1, 0);

        ExportTask task = new ExportTask();
        task.setId(44L);
        assertThrows(CancellationException.class, () -> service.exportUsers(task));
        assertFalse(exportDir.resolve("用户数据_44.xlsx").toFile().exists());
        assertNotEquals("completed", task.getStatus());
    }

    @Test
    void cancellationUsesAnAtomicConditionalUpdate() {
        IUserService users = mock(IUserService.class);
        ExportTaskMapper mapper = mock(ExportTaskMapper.class);
        ExportTaskServiceImpl service = exportService(users, mapper);
        when(mapper.update(isNull(), any())).thenReturn(0, 1);

        assertFalse(service.cancelTask(45L, 9L));
        assertTrue(service.cancelTask(45L, 9L));
        verify(mapper, times(2)).update(isNull(), any());
    }

    @Test
    void fullExecutorFailsFastInsteadOfRunningExportOnRequestThread() {
        LoginUser operator = new LoginUser();
        operator.setId(9L);
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(9L, "ROLE_USER", null, operator));
        ExportTaskMapper mapper = mock(ExportTaskMapper.class);
        when(mapper.insert(any(ExportTask.class))).thenAnswer(invocation -> {
            ExportTask task = invocation.getArgument(0);
            task.setId(51L);
            return 1;
        });
        when(mapper.update(isNull(), any())).thenReturn(1);
        ExportTaskServiceImpl service = exportService(mock(IUserService.class), mapper);
        Executor executor = mock(Executor.class);
        doThrow(new RejectedExecutionException()).when(executor).execute(any(Runnable.class));
        ReflectionTestUtils.setField(service, "exportTaskExecutor", executor);

        ServiceException failure = assertThrows(ServiceException.class,
                () -> service.createAndExecute("用户导出", "user", "{}", 9L));
        assertTrue(failure.getMessage().contains("导出队列繁忙"));
        verify(mapper).update(isNull(), any());
    }

    private ExportTaskServiceImpl exportService(IUserService users) {
        ExportTaskMapper mapper = mock(ExportTaskMapper.class);
        when(mapper.update(isNull(), any())).thenReturn(1);
        return exportService(users, mapper);
    }

    private ExportTaskServiceImpl exportService(IUserService users, ExportTaskMapper mapper) {
        ExportTaskServiceImpl service = new ExportTaskServiceImpl();
        ReflectionTestUtils.setField(service, "userService", users);
        ReflectionTestUtils.setField(service, "exportDir", exportDir.toString());
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
        return service;
    }

    private UserDTO user(int id) {
        UserDTO dto = new UserDTO();
        dto.setId((long) id);
        dto.setUsername("user" + id);
        dto.setNickname("成员" + id);
        return dto;
    }
}
