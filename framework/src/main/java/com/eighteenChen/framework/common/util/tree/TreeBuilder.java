package com.eighteenChen.framework.common.util.tree;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 通用树结构构建器
 *
 * 用法：
 *   List<Dept> tree = TreeBuilder.build(depts, Dept::getId, Dept::getParentId, Dept::setChildren);
 */
public class TreeBuilder {

    /**
     * 将扁平列表构建为树结构
     *
     * @param list          扁平列表
     * @param idExtractor   获取节点 ID
     * @param pidExtractor  获取父节点 ID
     * @param childrenSetter 设置子节点列表
     * @param <T>           节点类型
     * @param <K>           ID 类型
     * @return 树结构列表（根节点）
     */
    public static <T, K> List<T> build(
            Collection<T> list,
            Function<T, K> idExtractor,
            Function<T, K> pidExtractor,
            ChildrenSetter<T> childrenSetter) {

        return build(list, idExtractor, pidExtractor, childrenSetter, null);
    }

    /**
     * 将扁平列表构建为树结构（指定根节点的 parentId 值）
     */
    public static <T, K> List<T> build(
            Collection<T> list,
            Function<T, K> idExtractor,
            Function<T, K> pidExtractor,
            ChildrenSetter<T> childrenSetter,
            K rootParentId) {

        if (list == null || list.isEmpty()) return new ArrayList<>();

        Map<K, T> nodeMap = list.stream()
                .collect(Collectors.toMap(idExtractor, Function.identity(), (a, b) -> a));

        List<T> roots = new ArrayList<>();

        for (T node : list) {
            K parentId = pidExtractor.apply(node);
            if (rootParentId != null && rootParentId.equals(parentId)) {
                roots.add(node);
            } else if (parentId == null || !nodeMap.containsKey(parentId)) {
                roots.add(node);
            } else {
                T parent = nodeMap.get(parentId);
                @SuppressWarnings("unchecked")
                List<T> children = (List<T>) childrenGetter(parent);
                if (children == null) {
                    children = new ArrayList<>();
                    childrenSetter.set(parent, children);
                }
                children.add(node);
            }
        }

        return roots;
    }

    /**
     * 将扁平列表构建为树结构（通过反射获取 children 字段）
     */
    public static <T> List<T> buildByReflection(
            Collection<T> list,
            Function<T, ?> idExtractor,
            Function<T, ?> pidExtractor) {

        if (list == null || list.isEmpty()) return new ArrayList<>();

        Map<Object, T> nodeMap = list.stream()
                .collect(Collectors.toMap(idExtractor, Function.identity(), (a, b) -> a));

        List<T> roots = new ArrayList<>();

        for (T node : list) {
            Object parentId = pidExtractor.apply(node);
            if (parentId == null || !nodeMap.containsKey(parentId)) {
                roots.add(node);
            } else {
                T parent = nodeMap.get(parentId);
                try {
                    var childrenField = parent.getClass().getDeclaredField("children");
                    childrenField.setAccessible(true);
                    @SuppressWarnings("unchecked")
                    List<T> children = (List<T>) childrenField.get(parent);
                    if (children == null) {
                        children = new ArrayList<>();
                        childrenField.set(parent, children);
                    }
                    children.add(node);
                } catch (Exception e) {
                    // 字段不存在或不可访问，跳过
                }
            }
        }

        return roots;
    }

    /**
     * 扁平化树结构为列表
     */
    public static <T> List<T> flatten(List<T> tree, ChildrenGetter<T> childrenGetter) {
        List<T> result = new ArrayList<>();
        flattenRecursive(tree, childrenGetter, result);
        return result;
    }

    private static <T> void flattenRecursive(List<T> nodes, ChildrenGetter<T> childrenGetter, List<T> result) {
        if (nodes == null) return;
        for (T node : nodes) {
            result.add(node);
            List<T> children = childrenGetter.get(node);
            if (children != null && !children.isEmpty()) {
                flattenRecursive(children, childrenGetter, result);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> List<T> childrenGetter(T node) {
        try {
            var field = node.getClass().getDeclaredField("children");
            field.setAccessible(true);
            return (List<T>) field.get(node);
        } catch (Exception e) {
            return null;
        }
    }

    /** 子节点设置器函数式接口 */
    @FunctionalInterface
    public interface ChildrenSetter<T> {
        void set(T parent, List<?> children);
    }

    /** 子节点获取器函数式接口 */
    @FunctionalInterface
    public interface ChildrenGetter<T> {
        List<T> get(T node);
    }
}
