package com.eighteenChen.service;

import com.eighteenChen.framework.mybatis.config.TenantProperties;
import io.jsonwebtoken.Claims;
import org.apache.commons.codec.binary.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AuthServiceTenantJwtTest {

    private static final String SECRET =
            Base64.encodeBase64String("0123456789abcdef0123456789abcdef".getBytes());

    @Test
    void disabledIsolationAllowsJwtWithoutTenantClaim() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(false);
        AuthService service = createService(properties);

        String token = service.createJWT(1L, "test", "ROLE_USER", List.of("ROLE_USER"),
                null, 60_000);
        Claims claims = service.parseJWT(token);

        assertNull(claims.get("tenantId"));
    }

    @Test
    void enabledIsolationRejectsJwtWithoutTenantClaim() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        AuthService service = createService(properties);

        assertThrows(IllegalArgumentException.class,
                () -> service.createJWT(1L, "test", "ROLE_USER", List.of("ROLE_USER"),
                        null, 60_000));
    }

    @Test
    void disabledIsolationOmitsTenantClaimEvenWhenCallerProvidesOne() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(false);
        AuthService service = createService(properties);

        String token = service.createJWT(1L, "test", "ROLE_USER", List.of("ROLE_USER"),
                12L, 60_000);

        assertNull(service.parseJWT(token).get("tenantId"));
    }

    @Test
    void enabledIsolationWritesValidTenantClaim() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        AuthService service = createService(properties);

        String token = service.createJWT(1L, "test", "ROLE_USER", List.of("ROLE_USER"),
                12L, 60_000);

        assertEquals(12L, service.parseJWT(token).get("tenantId", Long.class));
    }

    private AuthService createService(TenantProperties properties) {
        AuthService service = new AuthService(properties);
        ReflectionTestUtils.setField(service, "jwtSecret", SECRET);
        return service;
    }
}
