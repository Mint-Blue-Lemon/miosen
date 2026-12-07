package com.eighteenChen.framework.web.service;

import com.eighteenChen.ManagementEntity.Api;
import com.eighteenChen.ManagementEntity.ApiVersionRoute;
import com.eighteenChen.framework.security.api.ApiVersionProperties;
import com.eighteenChen.mapper.ApiVersionRouteMapper;
import com.eighteenChen.mapper.ApiMapper;
import com.eighteenChen.mapper.ApiSyncStateMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ApiSyncGovernanceTest {
    @org.junit.jupiter.api.BeforeAll static void metadata() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(new org.apache.ibatis.session.Configuration(), ""), Api.class);
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
                new org.apache.ibatis.builder.MapperBuilderAssistant(new org.apache.ibatis.session.Configuration(), ""), ApiVersionRoute.class);
    }
    private final ApiSyncService service = new ApiSyncService();
    private final ApiMapper mapper = mock(ApiMapper.class);
    private final ApiSyncStateMapper states = mock(ApiSyncStateMapper.class);
    private final ApiVersionRouteMapper routes = mock(ApiVersionRouteMapper.class);
    private final ApiRevisionService revisions = mock(ApiRevisionService.class);
    private final RequestMappingHandlerMapping mapping = mock(RequestMappingHandlerMapping.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final SimpleTransactionStatus transaction = new SimpleTransactionStatus();
    static class Controller { public String read() { return "ok"; } }

    @BeforeEach void prepare() throws Exception {
        RedissonClient redis = mock(RedissonClient.class);
        RLock lock = mock(RLock.class);
        when(redis.getLock(anyString())).thenReturn(lock);
        when(lock.tryLock(30, java.util.concurrent.TimeUnit.SECONDS)).thenReturn(true);
        when(lock.isHeldByCurrentThread()).thenReturn(true);
        when(transactions.getTransaction(any())).thenReturn(transaction);
        when(mapper.selectList(any())).thenReturn(List.of());
        when(mapper.insert(any(Api.class))).thenAnswer(call -> { ((Api) call.getArgument(0)).setId(7L); return 1; });
        when(mapper.updateById(any(Api.class))).thenReturn(1);
        when(routes.insert(any(ApiVersionRoute.class))).thenReturn(1);
        when(routes.updateById(any(ApiVersionRoute.class))).thenReturn(1);
        when(routes.selectList(any())).thenReturn(List.of());
        ReflectionTestUtils.setField(service, "baseMapper", mapper);
        ReflectionTestUtils.setField(service, "handlerMapping", mapping);
        ReflectionTestUtils.setField(service, "apiSyncStateMapper", states);
        ReflectionTestUtils.setField(service, "routeMapper", routes);
        ReflectionTestUtils.setField(service, "redissonClient", redis);
        ReflectionTestUtils.setField(service, "transactionManager", transactions);
        ReflectionTestUtils.setField(service, "revisions", revisions);
        ReflectionTestUtils.setField(service, "contracts", new ApiContractService());
        ReflectionTestUtils.setField(service, "applicationName", "system");
        ReflectionTestUtils.setField(service, "contextPath", "/management");
        ReflectionTestUtils.setField(service, "releaseId", "0.0.0");
        ReflectionTestUtils.setField(service, "appVersion", "0.0.0");
        HandlerMethod handler = new HandlerMethod(new Controller(), Controller.class.getMethod("read"));
        when(mapping.getHandlerMethods()).thenReturn(Map.of(RequestMappingInfo.paths("/fixture").methods(RequestMethod.GET).build(), handler));
    }

    @Test void definitionUpdatePreservesIdMenuAuthorizationAndManualDisabledState() {
        Api existing = new Api();
        existing.setId(25L);
        existing.setVersion(4L);
        existing.setRevision(3L);
        existing.setPermType(1);
        existing.setStatus(1);
        when(mapper.selectOne(any(), eq(false))).thenReturn(existing);
        assertEquals(1, service.syncApis());
        verify(routes).insert(org.mockito.ArgumentMatchers.<ApiVersionRoute>argThat(route -> route.getApiId().equals(25L)));
        verify(mapper, never()).updateById(any(Api.class));
        verify(mapper, never()).insert(any(Api.class));
        verify(transactions).commit(transaction);
    }

    @Test void twoRuntimeVersionsShareOneExistingLogicalApiAndAuthorization() {
        Api existing = new Api();
        existing.setId(25L);
        existing.setStatus(0);
        existing.setPermType(0);
        when(mapper.selectOne(any(), eq(false))).thenReturn(existing);
        ApiVersionProperties properties = new ApiVersionProperties();
        properties.setSupportedVersions(List.of("1.0", "2.0"));
        ReflectionTestUtils.setField(service, "apiVersions", properties);
        assertEquals(2, service.syncApis());
        var captured = org.mockito.ArgumentCaptor.forClass(ApiVersionRoute.class);
        verify(routes, times(2)).insert(captured.capture());
        assertEquals(List.of("1.0.0", "2.0.0"), captured.getAllValues().stream().map(Api::getApiVersion).toList());
        assertTrue(captured.getAllValues().stream().allMatch(route -> route.getApiId().equals(25L)));
        verify(mapper, never()).insert(any(Api.class));
        verify(mapper, never()).updateById(any(Api.class));
    }

    @Test void removalQueryIsScopedToTheCurrentRuntimeVersion() {
        assertEquals(1, service.syncApis());
        verify(routes, atLeastOnce()).selectList(org.mockito.ArgumentMatchers.argThat(wrapper -> {
            var lambda = (com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<ApiVersionRoute>) wrapper;
            lambda.getSqlSegment();
            return lambda.getParamNameValuePairs().containsValue("1.0.0")
                    && lambda.getParamNameValuePairs().containsValue("system");
        }));
        verify(mapper, never()).selectList(any());
    }

    @Test void sharedSummaryRetainsAuthorizationAndShowsAPartialVersionRemovalWithoutDisabling() {
        Api logical = new Api();
        logical.setId(25L);
        logical.setStatus(0);
        logical.setPermType(0);
        logical.setVersion(5L);
        var removed = new ApiVersionRoute();
        removed.setApiId(25L);
        removed.setApiVersion("1.0.0");
        removed.setRevision(4L);
        removed.setChangeType("REMOVED");
        removed.setChangedAt(new java.util.Date(2000));
        var active = new ApiVersionRoute();
        active.setApiId(25L);
        active.setApiVersion("2.0.0");
        active.setRevision(3L);
        active.setSignatureHash("active-v2");
        active.setPermType(2);
        active.setStatus(0);
        active.setChangeType("METADATA");
        active.setChangedAt(new java.util.Date(1000));
        when(mapper.selectOne(any(), eq(false))).thenReturn(logical);
        when(routes.selectList(any())).thenReturn(List.of(removed, active));
        ReflectionTestUtils.invokeMethod(service, "refreshLogicalDefinition", 25L);
        var saved = org.mockito.ArgumentCaptor.forClass(Api.class);
        verify(mapper).updateById(saved.capture());
        assertEquals(25L, saved.getValue().getId());
        assertEquals(5L, saved.getValue().getVersion());
        assertEquals(0, saved.getValue().getStatus());
        assertEquals(0, saved.getValue().getPermType());
        assertEquals("2.0.0", saved.getValue().getApiVersion());
        assertEquals("VERSION_REMOVED", saved.getValue().getChangeType());
        assertEquals(removed.getChangedAt(), saved.getValue().getChangedAt());
    }

    @Test void emptyScanDoesNotDeactivateExistingRoutes() {
        when(mapping.getHandlerMethods()).thenReturn(Map.of());
        assertThrows(IllegalStateException.class, service::syncApis);
        verifyNoInteractions(mapper);
    }

    @Test void ambiguousHandlersAreRejectedBeforeAnyRouteIsWritten() throws Exception {
        HandlerMethod handler = new HandlerMethod(new Controller(), Controller.class.getMethod("read"));
        when(mapping.getHandlerMethods()).thenReturn(Map.of(
                RequestMappingInfo.paths("/fixture").methods(RequestMethod.GET).headers("X-Version=1").build(), handler,
                RequestMappingInfo.paths("/fixture").methods(RequestMethod.GET).headers("X-Version=2").build(), handler));
        assertThrows(IllegalStateException.class, service::syncApis);
        verifyNoInteractions(mapper);
    }

    @Test void revisionWriteFailureRollsBackTheWholeServiceAndDoesNotCommitAcceptedState() {
        doThrow(new IllegalStateException("fixture failure")).when(revisions).record(any(), any(), any(), anyString(), anyString(), anyLong());
        assertThrows(IllegalStateException.class, service::syncApis);
        verify(transactions).rollback(transaction);
        verify(transactions, never()).commit(any());
        var state = org.mockito.ArgumentCaptor.forClass(com.eighteenChen.ManagementEntity.ApiSyncState.class);
        verify(states).insert(state.capture());
        assertEquals("FAILED", state.getValue().getStatus());
        assertNull(state.getValue().getReleaseId());
    }
}
