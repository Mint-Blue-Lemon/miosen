package com.eighteenChen.framework.common.util;

import java.util.*;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * 集合工具类
 */
public class CollUtils {

    /** 判断集合是否为空 */
    public static boolean isEmpty(Collection<?> coll) {
        return coll == null || coll.isEmpty();
    }

    /** 判断集合是否不为空 */
    public static boolean isNotEmpty(Collection<?> coll) {
        return !isEmpty(coll);
    }

    /** 判断 Map 是否为空 */
    public static boolean isEmpty(Map<?, ?> map) {
        return map == null || map.isEmpty();
    }

    /** 判断 Map 是否不为空 */
    public static boolean isNotEmpty(Map<?, ?> map) {
        return !isEmpty(map);
    }

    /** 新建 ArrayList */
    @SafeVarargs
    public static <T> List<T> newArrayList(T... elements) {
        List<T> list = new ArrayList<>();
        if (elements != null) {
            Collections.addAll(list, elements);
        }
        return list;
    }

    /** 新建 HashSet */
    @SafeVarargs
    public static <T> Set<T> newHashSet(T... elements) {
        Set<T> set = new HashSet<>();
        if (elements != null) {
            Collections.addAll(set, elements);
        }
        return set;
    }

    /** 新建 HashMap */
    public static <K, V> Map<K, V> newHashMap() {
        return new HashMap<>();
    }

    /** 取两个集合的交集 */
    public static <T> List<T> intersection(Collection<T> a, Collection<T> b) {
        if (isEmpty(a) || isEmpty(b)) return new ArrayList<>();
        Set<T> setB = new HashSet<>(b);
        return a.stream().filter(setB::contains).collect(Collectors.toList());
    }

    /** 取两个集合的差集（a 中有但 b 中没有的） */
    public static <T> List<T> difference(Collection<T> a, Collection<T> b) {
        if (isEmpty(a)) return new ArrayList<>();
        if (isEmpty(b)) return new ArrayList<>(a);
        Set<T> setB = new HashSet<>(b);
        return a.stream().filter(t -> !setB.contains(t)).collect(Collectors.toList());
    }

    /** 取两个集合的并集（去重） */
    public static <T> List<T> union(Collection<T> a, Collection<T> b) {
        Set<T> set = new LinkedHashSet<>();
        if (isNotEmpty(a)) set.addAll(a);
        if (isNotEmpty(b)) set.addAll(b);
        return new ArrayList<>(set);
    }

    /** 集合按字段分组 */
    public static <T, K> Map<K, List<T>> groupBy(Collection<T> coll, Function<T, K> keyExtractor) {
        if (isEmpty(coll)) return new HashMap<>();
        return coll.stream().collect(Collectors.groupingBy(keyExtractor));
    }

    /** 集合提取某个字段成 List */
    public static <T, R> List<R> map(Collection<T> coll, Function<T, R> mapper) {
        if (isEmpty(coll)) return new ArrayList<>();
        return coll.stream().map(mapper).collect(Collectors.toList());
    }

    /** 集合按条件过滤 */
    public static <T> List<T> filter(Collection<T> coll, Predicate<T> predicate) {
        if (isEmpty(coll)) return new ArrayList<>();
        return coll.stream().filter(predicate).collect(Collectors.toList());
    }

    /** 集合转 Map（key 重复时保留第一个） */
    public static <T, K> Map<K, T> toMap(Collection<T> coll, Function<T, K> keyExtractor) {
        if (isEmpty(coll)) return new HashMap<>();
        return coll.stream().collect(Collectors.toMap(keyExtractor, Function.identity(), (a, b) -> a));
    }

    /** List 分片 */
    public static <T> List<List<T>> partition(List<T> list, int size) {
        if (isEmpty(list) || size <= 0) return new ArrayList<>();
        List<List<T>> result = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size) {
            result.add(list.subList(i, Math.min(i + size, list.size())));
        }
        return result;
    }

    /** 安全获取 List 元素（越界返回 null） */
    public static <T> T get(List<T> list, int index) {
        if (list == null || index < 0 || index >= list.size()) return null;
        return list.get(index);
    }

    /** 获取集合第一个元素 */
    public static <T> T first(Collection<T> coll) {
        if (isEmpty(coll)) return null;
        if (coll instanceof List) return ((List<T>) coll).get(0);
        return coll.iterator().next();
    }

    /** 获取集合最后一个元素 */
    public static <T> T last(List<T> list) {
        if (isEmpty(list)) return null;
        return list.get(list.size() - 1);
    }
}
