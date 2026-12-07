package com.eighteenChen.standalone;

import com.fasterxml.jackson.databind.JsonNode;
import com.eighteenChen.framework.web.service.ApiContractService;
import com.eighteenChen.framework.web.service.ApiSyncService;
import io.swagger.v3.core.util.Json;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.support.AbstractBeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.mock.web.MockServletContext;
import org.springframework.stereotype.Controller;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

/** 从实际 Controller 生成契约，无数据库、Redis、Nacos 或业务 Bean 实例。 */
class ApiContractBaselineTest {
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    static class WebConfig implements org.springframework.web.servlet.config.annotation.WebMvcConfigurer {
        @Override
        public void configureApiVersioning(org.springframework.web.servlet.config.annotation.ApiVersionConfigurer configurer) {
            configurer.useRequestHeader("X-API-Version");
        }
    }

    @Test void declaredContractsRemainCompatibleWithReviewedBaseline() throws Exception {
        ApiContractService contracts = new ApiContractService();
        Map<String, JsonNode> current = new TreeMap<>();
        try (var context = new AnnotationConfigWebApplicationContext()) {
            context.setServletContext(new MockServletContext());
            context.register(WebConfig.class, StandaloneWebConfig.class);
            var scanner = new ClassPathScanningCandidateComponentProvider(false);
            scanner.addIncludeFilter(new AnnotationTypeFilter(Controller.class));
            // 延迟实例化只用于契约检查，启动 MVC 时只读取 Controller 类型和注解。
            context.addBeanFactoryPostProcessor(factory -> {
                for (var candidate : scanner.findCandidateComponents("com.eighteenChen.controller")) {
                    ((AbstractBeanDefinition) candidate).setLazyInit(true);
                    ((org.springframework.beans.factory.support.BeanDefinitionRegistry) factory)
                            .registerBeanDefinition(candidate.getBeanClassName(), candidate);
                }
            });
            context.refresh();
            var mapping = context.getBean(RequestMappingHandlerMapping.class);
            for (var entry : mapping.getHandlerMethods().entrySet()) {
                var info = entry.getKey();
                var methods = info.getMethodsCondition().getMethods();
                if (methods.isEmpty()) methods = java.util.Set.of(org.springframework.web.bind.annotation.RequestMethod.GET);
                for (var method : methods) for (String path : info.getPatternValues()) {
                    String key = method + " " + path;
                    String declaration = ApiSyncService.declaredApiVersion(info);
                    if (declaration != null) key += " @" + declaration;
                    assertFalse(current.containsKey(key), "重复路由无法独立授权: " + key);
                    current.put(key, Json.mapper().readTree(contracts.describe(info, entry.getValue(), method.name(), path)));
                }
            }
        }
        assertTrue(current.size() > 150, "契约扫描不能静默漏掉业务模块");
        Path baseline = Path.of("../docs/api/contracts.json");
        if (Boolean.getBoolean("core.api.contract.update")) {
            Files.createDirectories(baseline.getParent());
            Files.writeString(baseline, Json.mapper().writerWithDefaultPrettyPrinter().writeValueAsString(current) + "\n");
        }
        assertTrue(Files.exists(baseline), "缺少已评审的接口契约基线，参照 docs/api-versioning.md 生成");
        JsonNode previous = Json.mapper().readTree(Files.readString(baseline));
        ArrayList<String> breaking = new ArrayList<>();
        previous.fieldNames().forEachRemaining(key -> {
            JsonNode next = current.get(key);
            if (next == null) breaking.add("接口移除: " + key);
            else if (!previous.get(key).equals(next)) {
                String type = contracts.compatibility(previous.get(key).toString(), next.toString());
                if ("BREAKING".equals(type)) breaking.add("不兼容变更: " + key);
                if ("REVIEW".equals(type)) breaking.add("需评审的结构变更: " + key);
            }
        });
        assertTrue(breaking.isEmpty(), "请先评审调用方兼容性，再更新契约基线：\n" + String.join("\n", breaking));
    }
}
