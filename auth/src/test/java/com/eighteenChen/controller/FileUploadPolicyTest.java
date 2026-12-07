package com.eighteenChen.controller;

import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.security.token.JwtAuthenticationToken;
import com.eighteenChen.storage.FileStorageFactory;
import com.eighteenChen.storage.FileStorageStrategy;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class FileUploadPolicyTest {
    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void localStorageIsANormalUploadModeNotAnError() {
        FileStorageFactory factory = mock(FileStorageFactory.class);
        FileStorageStrategy strategy = mock(FileStorageStrategy.class);
        when(factory.getDefaultStrategy()).thenReturn(strategy);
        FileController controller = new FileController();
        ReflectionTestUtils.setField(controller, "fileStorageFactory", factory);
        LoginUser user = new LoginUser();
        user.setId(1L);
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(1L, "ROLE_USER", null, user));

        var response = controller.getUploadPolicy(123);

        assertThat(response.getCode()).isEqualTo(200);
        assertThat(response.getData()).isEqualTo(Map.of("uploadMode", "server"));
        verify(strategy, never()).generateUploadPolicy(any(), any());
    }
}
