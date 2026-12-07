package com.eighteenChen.framework.web.service;

import com.eighteenChen.ManagementEntity.Api;
import com.eighteenChen.framework.web.config.CoreApiNamespace;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ApiSyncServiceTest {

    @Test
    void integratedApiPathsRetainTheirDistributedOwners() {
        assertEquals("auth", CoreApiNamespace.serviceNameForPath("/common/auth/refresh", "standalone"));
        assertEquals("messaging", CoreApiNamespace.serviceNameForPath("/messaging/notification/list", "standalone"));
        assertEquals("system", CoreApiNamespace.serviceNameForPath("/management/user/page", "standalone"));
        assertEquals("standalone", CoreApiNamespace.serviceNameForPath("/management-extra", "standalone"));
    }

    @Test
    void runtimeIdentityIncludesVersionWhileNormalizingTheService() {
        Api api = new Api();
        api.setServiceName("System");
        api.setHttpMethod("get");
        api.setPath("management/user/{id}/");
        api.setApiVersion(null);

        assertEquals("system|GET|/management/user/{id}|1.0.0", ApiSyncService.apiIdentity(api));
    }
}
