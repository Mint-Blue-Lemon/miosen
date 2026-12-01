package com.eighteenChen.framework.web.service;

import com.eighteenChen.ManagementEntity.Api;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApiSyncServiceTest {

    @Test
    void apiIdentityUsesTheRuntimeServiceMethodAndPathOnly() {
        Api api = new Api();
        api.setServiceName("System");
        api.setHttpMethod("get");
        api.setPath("management/user/{id}/");
        api.setApiVersion(null);

        assertEquals("System|GET|/management/user/{id}", ApiSyncService.apiIdentity(api));
    }
}
