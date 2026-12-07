package com.eighteenChen.framework.web.service;

import com.eighteenChen.ManagementEntity.Api;
import com.eighteenChen.ManagementEntity.ApiRevision;
import com.eighteenChen.mapper.ApiRevisionMapper;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ApiRevisionServiceTest {
    @org.junit.jupiter.api.BeforeAll static void metadata() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(new org.apache.ibatis.session.Configuration(), ""), ApiRevision.class);
    }
    private final ApiRevisionMapper mapper = mock(ApiRevisionMapper.class);
    private final ApiRevisionService service = new ApiRevisionService(mapper, new ApiContractService());

    private Api api(long revision) {
        Api api = new Api();
        api.setId(9L);
        api.setRevision(revision);
        api.setSignatureHash("signature");
        api.setContractHash("contract");
        api.setContractJson("{}");
        return api;
    }

    @Test void unchangedDefinitionDoesNotCreateRevision() {
        service.record(api(3), api(3), null, "1.0.0", "1.0.0", 0);
        verifyNoInteractions(mapper);
    }

    @Test void responseSnapshotContainsPlainDataRatherThanForeignJsonTreeObjects() {
        Api api = api(1);
        api.setContractJson("{\"openapi\":\"3.0.3\",\"paths\":{}}");
        var contract = (java.util.Map<?, ?>) service.snapshot(api).get("contract");
        assertEquals("3.0.3", contract.get("openapi"));
        assertInstanceOf(java.util.Map.class, contract.get("paths"));
    }

    @Test void legacyRowsGainBaselineWithoutChangingIdentity() {
        Api current = api(0);
        service.record(current, api(0), null, "1.0.0", "1.0.0", 0);
        ArgumentCaptor<ApiRevision> saved = ArgumentCaptor.forClass(ApiRevision.class);
        verify(mapper).insert(saved.capture());
        assertEquals("BASELINE", saved.getValue().getChangeType());
        assertEquals(9L, saved.getValue().getApiId());
        assertEquals(1L, current.getRevision());
    }

    @Test void restoredDefinitionBecomesPresentAndRevisionSequenceContinues() {
        ApiRevision previous = new ApiRevision();
        previous.setRevision(3L);
        previous.setSnapshotJson("{\"present\":false}");
        when(mapper.selectOne(any())).thenReturn(previous);
        Api current = api(3);
        current.setChangeType("REMOVED");
        service.record(current, api(3), "RESTORED", "old-code-new-deployment", "1.0.0", 4);
        var saved = ArgumentCaptor.forClass(ApiRevision.class);
        verify(mapper).insert(saved.capture());
        assertEquals(4L, current.getRevision());
        assertTrue(saved.getValue().getSnapshotJson().contains("\"present\":true"));
        assertTrue(saved.getValue().getDiffJson().contains("/present"));
    }

    @Test void versionsShareRevisionNumbersButDifferencesUseOnlyTheSameBusinessVersion() {
        ApiRevision global = new ApiRevision();
        global.setRevision(10L);
        global.setSnapshotJson("{\"name\":\"last-v1\"}");
        ApiRevision version = new ApiRevision();
        version.setRevision(8L);
        version.setSnapshotJson("{\"name\":\"old-v2\",\"apiVersion\":\"2.0.0\"}");
        when(mapper.selectOne(any())).thenReturn(global, version);
        var current = new com.eighteenChen.ManagementEntity.ApiVersionRoute();
        org.springframework.beans.BeanUtils.copyProperties(api(8), current);
        current.setId(200L);
        current.setApiId(9L);
        current.setApiVersion("2.0.0");
        current.setDescription("new-v2");
        current.setSignatureHash("new-signature");
        service.record(current, api(8), null, "fixture-release", "1.0.0", 12);
        var saved = ArgumentCaptor.forClass(ApiRevision.class);
        verify(mapper).insert(saved.capture());
        assertEquals(9L, saved.getValue().getApiId());
        assertEquals(11L, saved.getValue().getRevision());
        assertEquals("2.0.0", saved.getValue().getApiVersion());
        assertTrue(saved.getValue().getDiffJson().contains("old-v2"));
        assertFalse(saved.getValue().getDiffJson().contains("last-v1"));
    }
}
