package com.eighteenChen.framework.web.service;

import com.eighteenChen.ManagementEntity.ApiSyncState;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ApiReleasePolicyTest {
    private ApiSyncState accepted(long generation, String release) {
        ApiSyncState state = new ApiSyncState();
        state.setGeneration(generation);
        state.setReleaseId(release);
        return state;
    }

    @Test void semanticVersionsUseNumericOrderingIncludingPrereleases() {
        assertNull(ApiReleasePolicy.rejection(0, "1.10.0", accepted(0, "1.9.0")));
        assertNotNull(ApiReleasePolicy.rejection(0, "1.9.0", accepted(0, "1.10.0")));
        assertNull(ApiReleasePolicy.rejection(0, "v1.10.0", accepted(0, "1.10.0-rc.2")));
        assertNotNull(ApiReleasePolicy.rejection(0, "1.10.0-rc.1", accepted(0, "1.10.0")));
    }

    @Test void rollbackUsesHigherDeploymentGenerationAndRejectsOldReplicas() {
        assertNull(ApiReleasePolicy.rejection(43, "1.9.0", accepted(42, "1.10.0")));
        assertNotNull(ApiReleasePolicy.rejection(41, "1.11.0", accepted(42, "1.10.0")));
        assertNotNull(ApiReleasePolicy.rejection(42, "different-commit", accepted(42, "original-commit")));
        assertNotNull(ApiReleasePolicy.rejection(0, "1.11.0", accepted(42, "1.10.0")));
    }

    @Test void opaqueLabelsRequireGenerationAndRepeatedDevelopmentStartsAreAllowed() {
        assertNotNull(ApiReleasePolicy.rejection(0, "sha-a", accepted(0, "sha-b")));
        assertNull(ApiReleasePolicy.rejection(0, "0.0.0", accepted(0, "0.0.0")));
        assertNull(ApiReleasePolicy.rejection(1, "sha-a", accepted(0, "sha-b")));
    }
}
