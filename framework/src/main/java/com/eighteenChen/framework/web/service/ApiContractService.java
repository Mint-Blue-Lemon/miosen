package com.eighteenChen.framework.web.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.core.converter.AnnotatedType;
import io.swagger.v3.core.converter.ModelConverters;
import io.swagger.v3.core.util.Json;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.parameters.Parameter;
import io.swagger.v3.oas.models.parameters.RequestBody;
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.responses.ApiResponses;
import org.openapitools.openapidiff.core.OpenApiCompare;
import org.springframework.core.MethodParameter;
import org.springframework.core.ResolvableType;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;

import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

/** 只读取声明的类型和约束，不读取请求、对象实例或运行时配置值。 */
@Component
public class ApiContractService {
    public String describe(RequestMappingInfo mapping, HandlerMethod handler, String method, String path) {
        OpenAPI document = new OpenAPI().openapi("3.0.3").info(new Info().title("API").version("1"))
                .components(new Components());
        Operation operation = new Operation();
        for (MethodParameter parameter : handler.getMethodParameters()) {
            parameter.initParameterNameDiscovery(new org.springframework.core.DefaultParameterNameDiscoverer());
            org.springframework.web.bind.annotation.RequestBody body = parameter.getParameterAnnotation(org.springframework.web.bind.annotation.RequestBody.class);
            if (body != null) {
                operation.requestBody(new RequestBody().required(body.required())
                        .content(content(mapping.getConsumesCondition().getConsumableMediaTypes().stream()
                                .map(Object::toString).toList(), schema(parameter.getGenericParameterType(), parameter.getParameterAnnotations(), document))));
                continue;
            }
            RequestParam query = parameter.getParameterAnnotation(RequestParam.class);
            PathVariable variable = parameter.getParameterAnnotation(PathVariable.class);
            RequestHeader header = parameter.getParameterAnnotation(RequestHeader.class);
            CookieValue cookie = parameter.getParameterAnnotation(CookieValue.class);
            RequestPart part = parameter.getParameterAnnotation(RequestPart.class);
            if (part != null || MultipartFile.class.isAssignableFrom(parameter.getParameterType())) {
                // Multipart 与普通 JSON 使用相同的 schema 转换，保留文件字段和必填约束。
                RequestBody multipart = operation.getRequestBody();
                if (multipart == null) {
                    multipart = new RequestBody().content(new Content().addMediaType("multipart/form-data",
                            new MediaType().schema(new Schema<>().type("object"))));
                    operation.requestBody(multipart);
                }
                Schema form = multipart.getContent().get("multipart/form-data").getSchema();
                String name = part != null ? name(part.name(), part.value(), parameter)
                        : query != null ? name(query.name(), query.value(), parameter) : name("", "", parameter);
                form.addProperty(name, schema(parameter.getGenericParameterType(), parameter.getParameterAnnotations(), document));
                if (part != null ? part.required() : query == null || query.required()) form.addRequiredItem(name);
                continue;
            }
            if (query != null || variable != null || header != null || cookie != null) {
                String in = variable != null ? "path" : header != null ? "header" : cookie != null ? "cookie" : "query";
                String name = variable != null ? name(variable.name(), variable.value(), parameter)
                        : header != null ? name(header.name(), header.value(), parameter)
                        : cookie != null ? name(cookie.name(), cookie.value(), parameter) : name(query.name(), query.value(), parameter);
                boolean required = variable != null || (header != null ? header.required() && ValueConstants.DEFAULT_NONE.equals(header.defaultValue())
                        : cookie != null ? cookie.required() && ValueConstants.DEFAULT_NONE.equals(cookie.defaultValue())
                        : query.required() && ValueConstants.DEFAULT_NONE.equals(query.defaultValue()));
                required = required && !Optional.class.isAssignableFrom(parameter.getParameterType());
                operation.addParametersItem(new Parameter().name(name).in(in).required(required)
                        .schema(schema(parameter.getGenericParameterType(), parameter.getParameterAnnotations(), document)));
            } else if (!isInfrastructure(parameter.getParameterType())) {
                Schema value = schema(parameter.getGenericParameterType(), document);
                Schema resolved = dereference(value, document);
                if (resolved.getProperties() != null) {
                    Map<String, Schema> properties = resolved.getProperties();
                    properties.forEach((key, field) -> operation.addParametersItem(new Parameter().name(key).in("query")
                            .required(resolved.getRequired() != null && resolved.getRequired().contains(key)).schema(field)));
                } else {
                    operation.addParametersItem(new Parameter().name(name("", "", parameter)).in("query").required(false).schema(value));
                }
            }
        }
        Type returnType = handler.getMethod().getGenericReturnType();
        if (org.springframework.http.HttpEntity.class.isAssignableFrom(handler.getReturnType().getParameterType())) {
            returnType = ResolvableType.forMethodReturnType(handler.getMethod()).as(org.springframework.http.HttpEntity.class).getGeneric(0).getType();
        }
        ApiResponse response = new ApiResponse().description("成功响应");
        if (handler.getMethod().getReturnType() != void.class) {
            response.content(content(mapping.getProducesCondition().getProducibleMediaTypes().stream()
                    .map(Object::toString).toList(), schema(returnType, document)));
        }
        operation.responses(new ApiResponses().addApiResponse("200", response));
        if (!mapping.getParamsCondition().isEmpty()) operation.addExtension("x-spring-params", mapping.getParamsCondition().toString());
        if (!mapping.getHeadersCondition().isEmpty()) operation.addExtension("x-spring-headers", mapping.getHeadersCondition().toString());
        String apiVersion = ApiSyncService.declaredApiVersion(mapping);
        if (apiVersion != null) operation.addExtension("x-spring-api-version", apiVersion);
        if (operation.getParameters() != null) operation.getParameters().sort(Comparator.comparing(Parameter::getIn).thenComparing(Parameter::getName));
        PathItem item = new PathItem();
        item.operation(PathItem.HttpMethod.valueOf(method), operation);
        document.paths(new Paths().addPathItem(path, item));
        return canonical(document);
    }

    private Schema schema(Type type, OpenAPI document) {
        return schema(type, null, document);
    }

    private Schema schema(Type type, java.lang.annotation.Annotation[] annotations, OpenAPI document) {
        if (type instanceof Class<?> cls && MultipartFile.class.isAssignableFrom(cls)) return new Schema<>().type("string").format("binary");
        var resolved = ModelConverters.getInstance().resolveAsResolvedSchema(new AnnotatedType(type).ctxAnnotations(annotations).resolveAsRef(true));
        if (resolved.schema == null) throw new IllegalStateException("无法解析接口类型: " + type.getTypeName());
        resolved.referencedSchemas.forEach(document.getComponents()::addSchemas);
        return resolved.schema;
    }

    private Schema dereference(Schema value, OpenAPI document) {
        return value.get$ref() == null ? value : document.getComponents().getSchemas().get(value.get$ref().substring(value.get$ref().lastIndexOf('/') + 1));
    }

    private Content content(List<String> mediaTypes, Schema schema) {
        Content result = new Content();
        (mediaTypes.isEmpty() ? List.of("application/json") : mediaTypes).stream().sorted()
                .forEach(type -> result.addMediaType(type, new MediaType().schema(schema)));
        return result;
    }

    private boolean isInfrastructure(Class<?> cls) {
        return cls.getName().startsWith("jakarta.servlet.") || cls.getName().startsWith("org.springframework.")
                || java.security.Principal.class.isAssignableFrom(cls);
    }

    private String name(String name, String value, MethodParameter parameter) {
        return !name.isBlank() ? name : !value.isBlank() ? value : Objects.requireNonNullElse(parameter.getParameterName(), "arg" + parameter.getParameterIndex());
    }

    public String compatibility(String before, String after) {
        try {
            if (!Objects.equals(Json.mapper().readTree(before).at("/paths"), Json.mapper().readTree(after).at("/paths"))
                    && (before.contains("x-spring-") || after.contains("x-spring-"))) return "REVIEW";
            var diff = OpenApiCompare.fromSpecifications(Json.mapper().readValue(before, OpenAPI.class), Json.mapper().readValue(after, OpenAPI.class));
            if (diff.isIncompatible()) return "BREAKING";
            // 可选响应字段删除在 OpenAPI 规则中可能兼容，仍需核对实际调用方。
            if (differences(before, after).stream().anyMatch(change -> change.get("after").isEmpty()
                    && change.get("field").contains("/properties/"))) return "REVIEW";
            return "COMPATIBLE";
        } catch (Exception error) {
            // 不把无法判断的结构变更标为兼容；原始差异仍写入修订记录。
            return "REVIEW";
        }
    }

    public String canonical(Object value) {
        try { return Json.mapper().writeValueAsString(sort(Json.mapper().valueToTree(value))); }
        catch (Exception error) { throw new IllegalStateException("接口定义序列化失败", error); }
    }

    private JsonNode sort(JsonNode node) {
        if (node.isObject()) {
            ObjectNode sorted = Json.mapper().createObjectNode();
            var names = new TreeSet<String>();
            node.fieldNames().forEachRemaining(names::add);
            names.forEach(name -> sorted.set(name, sort(node.get(name))));
            return sorted;
        }
        if (node.isArray()) {
            var sorted = Json.mapper().createArrayNode();
            node.forEach(item -> sorted.add(sort(item)));
            return sorted;
        }
        return node;
    }

    public String hash(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception error) { throw new IllegalStateException(error); }
    }

    public List<Map<String, String>> differences(String before, String after) {
        try {
            List<Map<String, String>> changes = new ArrayList<>();
            diff("", before == null ? null : Json.mapper().readTree(before), Json.mapper().readTree(after), changes);
            return changes;
        } catch (Exception error) { throw new IllegalStateException("接口差异读取失败", error); }
    }

    private void diff(String path, JsonNode before, JsonNode after, List<Map<String, String>> changes) {
        if (Objects.equals(before, after)) return;
        if (before != null && after != null && before.isObject() && after.isObject()) {
            Set<String> names = new TreeSet<>();
            before.fieldNames().forEachRemaining(names::add);
            after.fieldNames().forEachRemaining(names::add);
            for (String name : names) diff(path + "/" + name.replace("~", "~0").replace("/", "~1"), before.get(name), after.get(name), changes);
        } else {
            changes.add(Map.of("field", path.isEmpty() ? "/" : path, "before", before == null ? "" : before.toString(), "after", after == null ? "" : after.toString()));
        }
    }
}
