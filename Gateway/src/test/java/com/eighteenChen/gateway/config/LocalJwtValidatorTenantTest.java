package com.eighteenChen.gateway.config;

import com.eighteenChen.framework.mybatis.config.TenantProperties;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.apache.commons.codec.binary.Base64;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LocalJwtValidatorTenantTest {

    private static final String SECRET =
            Base64.encodeBase64String("0123456789abcdef0123456789abcdef".getBytes());

    @Test
    void disabledIsolationAcceptsLegacyTenantlessToken() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(false);
        LocalJwtValidator validator = createValidator(properties);
        String token = createToken(null);

        assertTrue(validator.validateToken(token));
        assertNull(validator.getTenantIdFromToken(token));
    }

    @Test
    void enabledIsolationRejectsTenantlessToken() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        LocalJwtValidator validator = createValidator(properties);

        assertFalse(validator.validateToken(createToken(null)));
    }

    @Test
    void enabledIsolationAcceptsValidTenantToken() {
        TenantProperties properties = new TenantProperties();
        properties.setEnabled(true);
        LocalJwtValidator validator = createValidator(properties);
        String token = createToken(44L);

        assertTrue(validator.validateToken(token));
        assertEquals(44L, validator.getTenantIdFromToken(token));
    }

    private LocalJwtValidator createValidator(TenantProperties properties) {
        LocalJwtValidator validator = new LocalJwtValidator(properties);
        ReflectionTestUtils.setField(validator, "secret", SECRET);
        return validator;
    }

    private String createToken(Long tenantId) {
        var builder = Jwts.builder()
                .id("100")
                .subject("ROLE_USER")
                .issuedAt(new Date())
                .expiration(new Date(System.currentTimeMillis() + 60_000))
                .signWith(Keys.hmacShaKeyFor(Base64.decodeBase64(SECRET)));
        if (tenantId != null) {
            builder.claim("tenantId", tenantId);
        }
        return builder.compact();
    }
}
