package com.eighteenChen.framework.security.api;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiAccessPolicyCacheTest {

    @Test
    void exactPathIsCheckedBeforeVariableAndCatchAllPaths() {
        List<String> fields = ApiAccessPolicyCache.lookupFields("get", "/management/user/42");

        assertEquals("1.0.0|GET:/management/user/42", fields.get(0));
        assertTrue(fields.indexOf("1.0.0|GET:/management/user/*") > 0);
        assertTrue(fields.indexOf("1.0.0|GET:/management/user/**") > fields.indexOf("1.0.0|GET:/management/user/*"));
    }

    @Test
    void variableApiProducesAStableWildcardField() {
        Set<String> fields = ApiAccessPolicyCache.policyFields("GET", "/management/user/{id}");

        assertTrue(fields.contains("1.0.0|GET:/management/user/{id}"));
        assertTrue(fields.contains("1.0.0|GET:/management/user/*"));
    }

    @Test
    void disabledAndInvalidPoliciesAreRejected() {
        assertEquals(ApiAccessPolicyCache.POLICY_DISABLED,
                ApiAccessPolicyCache.policyValue(1, ApiAccessPolicyCache.PERM_TYPE_PUBLIC));
        assertEquals(ApiAccessPolicyCache.POLICY_DISABLED,
                ApiAccessPolicyCache.policyValue(0, 99));
        assertEquals(ApiAccessPolicyCache.POLICY_DISABLED,
                ApiAccessPolicyCache.parsePolicy("-1"));
    }

    @Test
    void allPermissionTypesKeepTheirDefinedMeaning() {
        assertEquals(ApiAccessPolicyCache.PERM_TYPE_AUTHENTICATED,
                ApiAccessPolicyCache.policyValue(0, ApiAccessPolicyCache.PERM_TYPE_AUTHENTICATED));
        assertEquals(ApiAccessPolicyCache.PERM_TYPE_LOGIN_REQUIRED,
                ApiAccessPolicyCache.policyValue(0, ApiAccessPolicyCache.PERM_TYPE_LOGIN_REQUIRED));
        assertEquals(ApiAccessPolicyCache.PERM_TYPE_PUBLIC,
                ApiAccessPolicyCache.policyValue(0, ApiAccessPolicyCache.PERM_TYPE_PUBLIC));
        assertEquals(ApiAccessPolicyCache.PERM_TYPE_PUBLIC,
                ApiAccessPolicyCache.parsePolicy("2"));
    }

    @Test
    void malformedCachedPolicyCannotBeAccepted() {
        assertThrows(NumberFormatException.class, () -> ApiAccessPolicyCache.parsePolicy("not-a-policy"));
        assertThrows(IllegalArgumentException.class, () -> ApiAccessPolicyCache.parsePolicy("3"));
    }
}
