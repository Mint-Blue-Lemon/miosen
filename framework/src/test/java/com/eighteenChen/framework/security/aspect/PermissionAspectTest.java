package com.eighteenChen.framework.security.aspect;

import com.eighteenChen.LoginUser;
import com.eighteenChen.UserEntity.Menu;
import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.security.annotation.RequiresInternalService;
import com.eighteenChen.framework.security.context.InternalServiceRequestContext;
import com.eighteenChen.framework.security.menu.MenuPermissionVersionGuard;
import com.eighteenChen.framework.security.token.JwtAuthenticationToken;
import com.eighteenChen.framework.web.service.ApiSyncService;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PermissionAspectTest {

    private static final String PAYMENT_CONFIG_PATH = "/payment/config/access-channels";

    @Mock
    private ApiSyncService apiSyncService;

    @Mock
    private MenuPermissionVersionGuard menuPermissionVersionGuard;

    @Mock
    private JoinPoint joinPoint;

    private PermissionAspect aspect;

    @BeforeEach
    void setUp() {
        aspect = new PermissionAspect();
        ReflectionTestUtils.setField(aspect, "apiSyncService", apiSyncService);
        ReflectionTestUtils.setField(aspect, "menuPermissionVersionGuard", menuPermissionVersionGuard);
        MockHttpServletRequest request = new MockHttpServletRequest("GET", PAYMENT_CONFIG_PATH);
        request.setRequestURI(PAYMENT_CONFIG_PATH);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }

    private void stubPaymentConfigurationRoute() {
        when(apiSyncService.getPermType(org.mockito.ArgumentMatchers.any(jakarta.servlet.http.HttpServletRequest.class))).thenReturn(0);
        when(apiSyncService.findMenuIds(org.mockito.ArgumentMatchers.any(jakarta.servlet.http.HttpServletRequest.class)))
                .thenReturn(List.of(7030L));
    }

    @AfterEach
    void clearContext() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @Test
    void acceptsAUserWithThePaymentConfigurationMenu() {
        stubPaymentConfigurationRoute();
        authenticate(1L, "ROLE_ADMIN", 7030);

        assertThatCode(() -> aspect.doBefore(joinPoint)).doesNotThrowAnyException();
    }

    @Test
    void rejectsAnAuthenticatedTenantUserWithoutThePaymentConfigurationMenu() {
        stubPaymentConfigurationRoute();
        authenticate(7L, "ROLE_TENANT_ADMIN", 7040);

        assertThatThrownBy(() -> aspect.doBefore(joinPoint))
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("没有操作权限");
    }

    @Test
    void acceptsTrustedInternalEndpointBeforeForwardedUserMenuChecks() throws NoSuchMethodException {
        MethodSignature signature = mock(MethodSignature.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(InternalEndpoint.class.getDeclaredMethod("call"));
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/payment/internal/orders");
        InternalServiceRequestContext.markTrusted(request, "Order");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        authenticate(7L, "ROLE_TENANT_ADMIN", 7040);

        assertThatCode(() -> aspect.doBefore(joinPoint)).doesNotThrowAnyException();
        verify(apiSyncService, never()).getPermType(org.mockito.ArgumentMatchers.any(jakarta.servlet.http.HttpServletRequest.class));
        verify(menuPermissionVersionGuard, never()).requireCurrent(org.mockito.ArgumentMatchers.any());
    }

    private void authenticate(Long userId, String role, int menuId) {
        Menu menu = new Menu();
        menu.setId(menuId);
        LoginUser user = new LoginUser();
        user.setId(userId);
        user.setRole(role);
        user.setRoleFlags(List.of(role));
        user.setMenus(List.of(menu));
        SecurityContextHolder.getContext().setAuthentication(
                new JwtAuthenticationToken(userId, role, role, user));
    }

    @RequiresInternalService
    static class InternalEndpoint {
        void call() {
        }
    }
}
