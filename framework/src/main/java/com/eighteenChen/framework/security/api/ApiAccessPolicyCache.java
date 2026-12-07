package com.eighteenChen.framework.security.api;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 接口访问策略的共享 Redis 索引。
 *
 * <p>接口策略由 system 的接口管理维护，所有服务和网关只通过该索引读取，
 * 不再依赖各应用自己的 Redis key 前缀或部署配置中的 URL 白名单。</p>
 */
public final class ApiAccessPolicyCache {

    /** 接口策略索引统一使用独立命名空间，避免被应用前缀隔离。 */
    /**
     * v3 按业务版本区分策略，旧进程不能读取新版的其他版本权限。
     */
    public static final String KEY_PREFIX = "miosen:security:api-policy:v3:";
    public static final int PERM_TYPE_AUTHENTICATED = 0;
    public static final int PERM_TYPE_LOGIN_REQUIRED = 1;
    public static final int PERM_TYPE_PUBLIC = 2;
    public static final int POLICY_DISABLED = -1;

    private static final Pattern PATH_VARIABLE = Pattern.compile("\\{[^/]+}");

    private ApiAccessPolicyCache() {
    }

    /**
     * 返回一个服务的接口策略 Hash key。
     */
    public static String indexKey(String serviceName) {
        return KEY_PREFIX + normalizeServiceName(serviceName);
    }

    /**
     * 返回 Hash field。field 中保留方法和路径，支持接口路径变量的通配别名。
     */
    public static String field(String method, String path) {
        return field(method, path, ApiVersions.DEFAULT);
    }

    public static String field(String method, String path, String apiVersion) {
        return ApiVersions.normalize(apiVersion == null ? ApiVersions.DEFAULT : apiVersion)
                + "|" + normalizeMethod(method) + ":" + normalizePath(path);
    }

    /**
     * 返回请求查找策略时需要尝试的 field，精确路径始终优先。
     * Spring MVC 的 {id} 和 /** 映射会在同步时写入对应的通配别名。
     */
    public static List<String> lookupFields(String method, String path) {
        return lookupFields(method, path, ApiVersions.DEFAULT);
    }

    public static List<String> lookupFields(String method, String path, String apiVersion) {
        String normalizedPath = normalizePath(path);
        Set<String> paths = new LinkedHashSet<>();
        paths.add(normalizedPath);

        String[] segments = splitSegments(normalizedPath);
        if (segments.length > 0 && segments.length <= 10) {
            // 生成单段通配和多段通配候选，覆盖一个接口中包含多个路径变量的情况。
            int combinations = 1 << segments.length;
            List<String> wildcardCandidates = new ArrayList<>();
            for (int mask = 1; mask < combinations; mask++) {
                StringBuilder candidate = new StringBuilder();
                for (int i = 0; i < segments.length; i++) {
                    candidate.append('/');
                    candidate.append((mask & (1 << i)) != 0 ? "*" : segments[i]);
                }
                wildcardCandidates.add(candidate.toString());
            }
            wildcardCandidates.sort(Comparator
                    .comparingInt(ApiAccessPolicyCache::wildcardCount)
                    .thenComparing(Comparator.comparingInt(String::length).reversed()));
            paths.addAll(wildcardCandidates);
        }

        // 匹配 /prefix/** 的接口映射，最长前缀优先。
        for (int i = segments.length; i >= 0; i--) {
            StringBuilder prefix = new StringBuilder();
            for (int j = 0; j < i; j++) {
                prefix.append('/').append(segments[j]);
            }
            if (prefix.length() == 0) {
                paths.add("/**");
            } else {
                paths.add(prefix + "/**");
            }
        }

        List<String> fields = new ArrayList<>(paths.size());
        for (String candidate : paths) {
            fields.add(field(method, candidate, apiVersion));
        }
        return fields;
    }

    /**
     * 为一个已登记接口生成精确 field 和路径变量通配 field。
     */
    public static Set<String> policyFields(String method, String path) {
        return policyFields(method, path, ApiVersions.DEFAULT);
    }

    public static Set<String> policyFields(String method, String path, String apiVersion) {
        String normalizedPath = normalizePath(path);
        Set<String> fields = new LinkedHashSet<>();
        fields.add(field(method, normalizedPath, apiVersion));

        String wildcardPath = PATH_VARIABLE.matcher(normalizedPath).replaceAll("*");
        fields.add(field(method, wildcardPath, apiVersion));
        return fields;
    }

    public static String normalizeServiceName(String serviceName) {
        if (serviceName == null || serviceName.isBlank()) {
            return "unknown";
        }
        return serviceName.trim().toLowerCase(Locale.ROOT);
    }

    public static String normalizeMethod(String method) {
        if (method == null || method.isBlank()) {
            return "GET";
        }
        return method.trim().toUpperCase();
    }

    public static String normalizePath(String path) {
        if (path == null || path.isBlank()) {
            return "/";
        }
        String normalized = path.trim();
        int queryIndex = normalized.indexOf('?');
        if (queryIndex >= 0) {
            normalized = normalized.substring(0, queryIndex);
        }
        if (!normalized.startsWith("/")) {
            normalized = "/" + normalized;
        }
        while (normalized.contains("//")) {
            normalized = normalized.replace("//", "/");
        }
        if (normalized.length() > 1 && normalized.endsWith("/")) {
            normalized = normalized.substring(0, normalized.length() - 1);
        }
        return normalized;
    }

    public static int parsePolicy(String value) {
        if (value == null || value.isBlank()) {
            return POLICY_DISABLED;
        }
        int policy = Integer.parseInt(value);
        if (policy != POLICY_DISABLED
                && policy != PERM_TYPE_AUTHENTICATED
                && policy != PERM_TYPE_LOGIN_REQUIRED
                && policy != PERM_TYPE_PUBLIC) {
            throw new IllegalArgumentException("接口权限类型无效: " + value);
        }
        return policy;
    }

    public static int policyValue(Integer status, Integer permType) {
        if (status != null && status != 0) {
            return POLICY_DISABLED;
        }
        if (permType == null) {
            return PERM_TYPE_AUTHENTICATED;
        }
        if (permType < PERM_TYPE_AUTHENTICATED || permType > PERM_TYPE_PUBLIC) {
            return POLICY_DISABLED;
        }
        return permType;
    }

    private static String[] splitSegments(String path) {
        String normalized = normalizePath(path);
        if ("/".equals(normalized)) {
            return new String[0];
        }
        return normalized.substring(1).split("/");
    }

    private static int wildcardCount(String path) {
        int count = 0;
        for (int i = 0; i < path.length(); i++) {
            if (path.charAt(i) == '*') {
                count++;
            }
        }
        return count;
    }
}
