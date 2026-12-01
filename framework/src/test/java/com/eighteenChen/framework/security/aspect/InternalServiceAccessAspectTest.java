package com.eighteenChen.framework.security.aspect;

import com.eighteenChen.framework.common.exception.ForbiddenException;
import com.eighteenChen.framework.security.context.InternalServiceRequestContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class InternalServiceAccessAspectTest {

    private final InternalServiceAccessAspect aspect = new InternalServiceAccessAspect();

    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void rejectsOrdinaryGatewayRequest() {
        bindRequest(new MockHttpServletRequest());

        assertThatThrownBy(aspect::requireInternalService)
                .isInstanceOf(ForbiddenException.class)
                .hasMessageContaining("内部服务");
    }

    @Test
    void acceptsRequestMarkedByAuthenticationFilter() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        InternalServiceRequestContext.markTrusted(request, "system");
        bindRequest(request);

        assertThatCode(aspect::requireInternalService).doesNotThrowAnyException();
    }

    private void bindRequest(MockHttpServletRequest request) {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}
