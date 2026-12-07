package com.eighteenChen.framework.web.service;

import io.swagger.v3.core.util.Json;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ApiContractServiceTest {
    private final ApiContractService contracts = new ApiContractService();

    record CreateUser(@NotBlank @Size(max = 40) String name) {}
    record UserView(long id, String name) {}
    static class Controller {
        public UserView create(@PathVariable("id") long id, @RequestParam(name = "search", required = false) String search,
                               @RequestBody CreateUser body) { return null; }
    }

    @Test
    void snapshotsUseDeclaredRequestResponseAndJakartaConstraints() throws Exception {
        var method = Controller.class.getMethod("create", long.class, String.class, CreateUser.class);
        var mapping = RequestMappingInfo.paths("/users/{id}").methods(RequestMethod.POST).build();
        var handler = new HandlerMethod(new Controller(), method);
        String value = contracts.describe(mapping, handler, "POST", "/users/{id}");
        var document = Json.mapper().readTree(value);
        assertEquals(40, document.at("/components/schemas/CreateUser/properties/name/maxLength").asInt());
        assertTrue(document.at("/components/schemas/CreateUser/required").toString().contains("name"));
        assertTrue(document.at("/components/schemas/UserView/properties/id").isObject());
        assertTrue(document.at("/paths/~1users~1{id}/post/requestBody/required").asBoolean());
        assertEquals(value, contracts.describe(mapping, handler, "POST", "/users/{id}"));
        assertFalse(value.contains("search-secret"));
    }

    @Test
    void matureComparatorDetectsNewRequiredParametersAndDeletedResponseFields() {
        String base = document(false, true, false);
        assertEquals("BREAKING", contracts.compatibility(base, document(true, true, false)));
        assertEquals("REVIEW", contracts.compatibility(base, document(false, false, false)));
        String requiredResponse = base.replace("\"type\":\"object\",\"properties\"", "\"type\":\"object\",\"required\":[\"name\"],\"properties\"");
        assertEquals("BREAKING", contracts.compatibility(requiredResponse, document(false, false, false)));
        assertEquals("COMPATIBLE", contracts.compatibility(base, document(false, true, true)));
    }

    @Test
    void malformedSnapshotIsNotDeclaredCompatible() {
        assertEquals("REVIEW", contracts.compatibility("broken", document(false, true, false)));
    }

    @Test
    void dictionaryOrderDoesNotCreateFalseRevisionsAndDifferencesHaveEscapedPointers() {
        assertEquals(contracts.canonical(Map.of("a", 1, "b", 2)), contracts.canonical(Map.of("b", 2, "a", 1)));
        var diff = contracts.differences("{\"a/b\":1}", "{\"a/b\":2}");
        assertEquals("/a~1b", diff.getFirst().get("field"));
        assertEquals("1", diff.getFirst().get("before"));
        assertEquals("2", diff.getFirst().get("after"));
    }

    private String document(boolean required, boolean name, boolean optional) {
        return """
            {"openapi":"3.0.3","info":{"title":"fixture","version":"1"},"paths":{"/users":{"get":{
              "parameters":[{"name":"limit","in":"query","required":%s,"schema":{"type":"integer"}}%s],
              "responses":{"200":{"description":"ok","content":{"application/json":{"schema":{
                "type":"object","properties":{"id":{"type":"integer"}%s}}}}}}
            }}}}
            """.formatted(required, optional ? ",{\"name\":\"search\",\"in\":\"query\",\"required\":false,\"schema\":{\"type\":\"string\"}}" : "",
                name ? ",\"name\":{\"type\":\"string\"}" : "");
    }
}
