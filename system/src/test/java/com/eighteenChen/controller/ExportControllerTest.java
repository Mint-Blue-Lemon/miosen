package com.eighteenChen.controller;

import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.eighteenChen.LoginUser;
import com.eighteenChen.ManagementEntity.ExportTask;
import com.eighteenChen.framework.common.exception.NotFoundException;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.security.token.JwtAuthenticationToken;
import com.eighteenChen.service.IExportTaskService;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ExportControllerTest {

    @TempDir
    Path exportDir;

    private final IExportTaskService tasks = mock(IExportTaskService.class);
    private final ExportController controller = new ExportController();

    @BeforeAll
    static void initializeMybatisMetadata() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new Configuration(), ""), ExportTask.class);
    }

    @BeforeEach
    void setUp() {
        LoginUser operator = new LoginUser();
        operator.setId(9L);
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(9L, "ROLE_USER", null, operator));
        ReflectionTestUtils.setField(controller, "exportTaskService", tasks);
        ReflectionTestUtils.setField(controller, "exportDir", exportDir.toString());
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void anotherUsersTaskIsNotVisibleOrCancellable() {
        ExportTask task = task(12L, "processing");
        when(tasks.getById(70L)).thenReturn(task);

        assertThrows(NotFoundException.class, () -> controller.getTaskStatus(70L));
        assertThrows(NotFoundException.class, () -> controller.cancelTask(70L));
        verify(tasks, never()).cancelTask(any(), any());
    }

    @Test
    void runningTaskCannotBeDeleted() {
        when(tasks.getById(71L)).thenReturn(task(9L, "processing"));

        assertThrows(ValidationException.class, () -> controller.deleteTask(71L));
        verify(tasks, never()).remove(any());
    }

    @Test
    void finishedTaskIsRemovedBeforeItsFile() throws Exception {
        ExportTask task = task(9L, "completed");
        task.setFileName("users.xlsx");
        Path file = Files.writeString(exportDir.resolve("users.xlsx"), "data");
        when(tasks.getById(72L)).thenReturn(task);
        when(tasks.remove(any())).thenReturn(false, true);

        assertThrows(ValidationException.class, () -> controller.deleteTask(72L));
        assertTrue(Files.exists(file));
        controller.deleteTask(72L);
        assertFalse(Files.exists(file));
    }

    private ExportTask task(Long ownerId, String status) {
        ExportTask task = new ExportTask();
        task.setUserId(ownerId);
        task.setStatus(status);
        return task;
    }
}
