package com.eighteenChen.framework.security.api;

import org.springframework.web.accept.SemanticApiVersionParser;

import java.util.Collection;

/** 请求、目录和服务发现使用相同的语义版本格式。 */
public final class ApiVersions {
    public static final String DEFAULT = "1.0.0";
    public static final String HEADER = "X-API-Version";
    private static final SemanticApiVersionParser PARSER = new SemanticApiVersionParser();

    private ApiVersions() {}

    public static String normalize(String value) {
        if (value == null || !value.trim().matches("[vV]?[0-9]+([.][0-9]+){0,2}")) {
            throw new IllegalArgumentException("接口版本必须是单个明确的语义版本");
        }
        return PARSER.parseVersion(value.trim()).toString();
    }

    public static String resolve(Collection<String> values, String defaultVersion) {
        if (values == null || values.isEmpty()) return normalize(defaultVersion);
        if (values.size() != 1) throw new IllegalArgumentException("接口版本请求头只能提供一次");
        return normalize(values.iterator().next());
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    public static int compare(String left, String right) {
        return ((Comparable) PARSER.parseVersion(left)).compareTo(PARSER.parseVersion(right));
    }
}
