package com.eighteenChen.framework.common.util;

import java.util.HashMap;
import java.util.Map;

/**
 * Map 构建工具（链式创建 Map）
 *
 * 用法：
 *   Map<String, Object> map = MapUtils.of("name", "张三", "age", 25);
 *   Map<String, Object> map = MapUtils.builder().put("k1", v1).put("k2", v2).build();
 */
public class MapUtils {

    /** 快速创建 Map（键值对交替传入） */
    public static <K, V> Map<K, V> of(Object... keyValues) {
        if (keyValues == null || keyValues.length == 0) return new HashMap<>();
        if (keyValues.length % 2 != 0) throw new IllegalArgumentException("参数必须是键值对");
        Map<K, V> map = new HashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            @SuppressWarnings("unchecked")
            K key = (K) keyValues[i];
            @SuppressWarnings("unchecked")
            V value = (V) keyValues[i + 1];
            map.put(key, value);
        }
        return map;
    }

    /** 创建 Builder */
    public static <K, V> Builder<K, V> builder() {
        return new Builder<>();
    }

    /** Builder 模式 */
    public static class Builder<K, V> {
        private final Map<K, V> map = new HashMap<>();

        public Builder<K, V> put(K key, V value) {
            map.put(key, value);
            return this;
        }

        public Builder<K, V> putIfNotNull(K key, V value) {
            if (value != null) map.put(key, value);
            return this;
        }

        public Map<K, V> build() {
            return map;
        }
    }
}
