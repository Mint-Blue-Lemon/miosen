package com.eighteenChen.framework.web.config;

public enum CoreApiNamespace {
    AUTH("auth", "/common"),
    SYSTEM("system", "/management"),
    MESSAGING("messaging", "/messaging");

    private final String serviceName;
    private final String prefix;

    CoreApiNamespace(String serviceName, String prefix) {
        this.serviceName = serviceName;
        this.prefix = prefix;
    }

    public String prefix() {
        return prefix;
    }

    public static String serviceNameForPath(String path, String defaultServiceName) {
        if (path != null) {
            for (CoreApiNamespace namespace : values()) {
                if (path.equals(namespace.prefix) || path.startsWith(namespace.prefix + "/")) {
                    return namespace.serviceName;
                }
            }
        }
        return defaultServiceName;
    }
}
