package com.eighteenChen.framework.common.util.json;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import com.alibaba.fastjson2.JSONWriter;
import com.alibaba.fastjson2.TypeReference;

import java.util.List;
import java.util.Map;

/**
 * JSON 工具类（基于 Fastjson2）
 */
public class JsonUtils {

    /** 对象转 JSON 字符串 */
    public static String toJson(Object obj) {
        if (obj == null) return null;
        return JSON.toJSONString(obj);
    }

    /** 对象转格式化 JSON 字符串 */
    public static String toPrettyJson(Object obj) {
        if (obj == null) return null;
        return JSON.toJSONString(obj, JSONWriter.Feature.PrettyFormat);
    }

    /** JSON 字符串转对象 */
    public static <T> T parse(String json, Class<T> clazz) {
        if (json == null || json.isBlank()) return null;
        return JSON.parseObject(json, clazz);
    }

    /** JSON 字符串转泛型对象 */
    public static <T> T parse(String json, TypeReference<T> typeRef) {
        if (json == null || json.isBlank()) return null;
        return JSON.parseObject(json, typeRef);
    }

    /** JSON 字符串转 JSONObject */
    public static JSONObject parseObject(String json) {
        if (json == null || json.isBlank()) return null;
        return JSON.parseObject(json);
    }

    /** JSON 字符串转 JSONArray */
    public static JSONArray parseArray(String json) {
        if (json == null || json.isBlank()) return null;
        return JSON.parseArray(json);
    }

    /** JSON 字符串转 List */
    public static <T> List<T> parseList(String json, Class<T> clazz) {
        if (json == null || json.isBlank()) return null;
        return JSON.parseArray(json, clazz);
    }

    /** JSON 字符串转 Map */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> parseMap(String json) {
        if (json == null || json.isBlank()) return null;
        return JSON.parseObject(json, Map.class);
    }

    /** 判断是否是有效的 JSON 字符串 */
    public static boolean isValidJson(String json) {
        if (json == null || json.isBlank()) return false;
        try {
            JSON.parse(json);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    /** 判断是否是 JSON 对象 */
    public static boolean isJsonObject(String json) {
        if (json == null) return false;
        json = json.trim();
        return json.startsWith("{") && json.endsWith("}");
    }

    /** 判断是否是 JSON 数组 */
    public static boolean isJsonArray(String json) {
        if (json == null) return false;
        json = json.trim();
        return json.startsWith("[") && json.endsWith("]");
    }

    /** 从 JSON 中获取嵌套值（支持点号路径，如 "a.b.c"） */
    public static Object getNestedValue(String json, String path) {
        if (json == null || path == null) return null;
        JSONObject obj = parseObject(json);
        if (obj == null) return null;
        String[] keys = path.split("\\.");
        JSONObject current = obj;
        for (int i = 0; i < keys.length - 1; i++) {
            current = current.getJSONObject(keys[i]);
            if (current == null) return null;
        }
        return current.get(keys[keys.length - 1]);
    }
}
