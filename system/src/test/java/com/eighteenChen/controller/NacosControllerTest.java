package com.eighteenChen.controller;

import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NacosControllerTest {

    private HttpServer server;
    private NacosController controller;

    @BeforeEach
    void setUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.start();
        String consoleAddr = "http://127.0.0.1:" + server.getAddress().getPort();
        controller = new NacosController(HttpClient.newHttpClient(), consoleAddr,
                "", "", "", "DEFAULT_GROUP");
    }

    @AfterEach
    void tearDown() {
        server.stop(0);
    }

    @Test
    void adaptsNacosThreeConsoleResponses() {
        respondJson("/v3/console/ns/service/list", """
                {"code":0,"message":"success","data":{"totalCount":1,"pageNumber":1,
                "pagesAvailable":1,"pageItems":[{"name":"system","groupName":"DEFAULT_GROUP",
                "clusterCount":1,"ipCount":1,"healthyInstanceCount":1}]}}
                """);
        respondJson("/v3/console/ns/service", """
                {"code":0,"message":"success","data":{"namespaceId":"public",
                "serviceName":"system","groupName":"DEFAULT_GROUP","protectThreshold":0.0,
                "ephemeral":true,"metadata":{}}}
                """);
        respondJson("/v3/console/ns/instance/list", """
                {"code":0,"message":"success","data":{"totalCount":1,"pageNumber":1,
                "pagesAvailable":1,"pageItems":[{"instanceId":"system-1","ip":"127.0.0.1",
                "port":9091,"healthy":true,"enabled":true,"clusterName":"DEFAULT"}]}}
                """);
        respondJson("/v3/console/cs/config/list", """
                {"code":0,"message":"success","data":{"totalCount":1,"pageNumber":1,
                "pagesAvailable":1,"pageItems":[{"id":"1","dataId":"miosen-common.yml",
                "groupName":"DEFAULT_GROUP","namespaceId":"public","type":"yaml",
                "content":"password: fixture-secret","encryptedDataKey":"fixture-encryption-key"}]}}
                """);
        respondJson("/v3/console/core/cluster/nodes", """
                {"code":0,"message":"success","data":[{"address":"nacos:8848","state":"UP",
                "extendInfo":{"version":"3.2.3"}}]}
                """);

        Result<Object> servicesResult = controller.getServices(1, 20);
        Result<Object> detailResult = controller.getServiceDetail("system", "DEFAULT_GROUP");
        Result<Object> instancesResult = controller.getServiceInstances("system", "DEFAULT_GROUP", 1, 100);
        Result<Object> configsResult = controller.getConfigs(1, 20);
        Result<Object> clusterResult = controller.getClusterStatus();

        assertThat(servicesResult.getCode()).isEqualTo(Constants.CODE_200);
        JSONObject services = (JSONObject) servicesResult.getData();
        assertThat(services.getIntValue("totalCount")).isEqualTo(1);
        assertThat(services.getJSONArray("pageItems").getJSONObject(0).getString("name")).isEqualTo("system");

        JSONObject detail = (JSONObject) detailResult.getData();
        assertThat(detail.getString("groupName")).isEqualTo("DEFAULT_GROUP");

        JSONObject instances = (JSONObject) instancesResult.getData();
        assertThat(instances.getJSONArray("pageItems").getJSONObject(0).getIntValue("port")).isEqualTo(9091);

        assertThat(configsResult.getCode()).isEqualTo(Constants.CODE_200);
        Map<?, ?> configs = (Map<?, ?>) configsResult.getData();
        assertThat(configs.get("totalCount")).isEqualTo(1);
        assertThat(configs.get("pageNumber")).isEqualTo(1);
        JSONObject config = ((JSONArray) configs.get("pageItems")).getJSONObject(0);
        assertThat(config.getString("dataId")).isEqualTo("miosen-common.yml");
        assertThat(config).doesNotContainKeys("content", "encryptedDataKey");

        JSONArray nodes = (JSONArray) clusterResult.getData();
        assertThat(nodes.getJSONObject(0).getString("state")).isEqualTo("UP");
    }

    @Test
    void preservesAnExplicitConsoleContextPath() {
        respondJson("/custom/v3/console/ns/service/list", """
                {"code":0,"data":{"totalCount":0,"pageItems":[]}}
                """);
        controller = new NacosController(HttpClient.newHttpClient(),
                "http://127.0.0.1:" + server.getAddress().getPort() + "/custom/",
                "", "", "", "DEFAULT_GROUP");
        assertThat(controller.getServices(1, 20).getCode()).isEqualTo(Constants.CODE_200);
    }

    @Test
    void reportsUpstreamHttpErrorsInsteadOfReturningEmptySuccess() {
        server.createContext("/v3/console/ns/service/list", exchange -> {
            exchange.sendResponseHeaders(404, -1);
            exchange.close();
        });

        Result<Object> result = controller.getServices(1, 20);

        assertThat(result.getCode()).isEqualTo(Constants.CODE_500);
        assertThat(result.getMsg()).contains("Nacos控制台返回HTTP 404");
        assertThat(result.getData()).isNull();
    }

    @Test
    void reportsUnconfiguredMonitoringWithoutCallingAConsole() {
        controller = new NacosController(null, " ", "", "", "", "DEFAULT_GROUP");

        for (Result<Object> result : java.util.List.of(controller.getServices(1, 20),
                controller.getServiceDetail("system", null), controller.getServiceInstances("system", null, 1, 20),
                controller.getConfigs(1, 20), controller.getClusterStatus())) {
            assertThat(result.getCode()).isEqualTo(Constants.CODE_500);
            assertThat(result.getMsg()).isEqualTo("未配置 Nacos 监控");
        }
    }

    private void respondJson(String path, String body) {
        server.createContext(path, exchange -> writeJson(exchange, body));
    }

    private void writeJson(HttpExchange exchange, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json;charset=UTF-8");
        exchange.sendResponseHeaders(200, response.length);
        exchange.getResponseBody().write(response);
        exchange.close();
    }
}
