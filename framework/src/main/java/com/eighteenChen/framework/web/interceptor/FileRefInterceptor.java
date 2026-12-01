package com.eighteenChen.framework.web.interceptor;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.inner.InnerInterceptor;
import org.apache.ibatis.mapping.SqlCommandType;
import com.eighteenChen.Common.FileReference;
import com.eighteenChen.annotation.FileRef;
import com.eighteenChen.mapper.FileReferenceMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.executor.Executor;
import org.apache.ibatis.mapping.MappedStatement;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;

import java.lang.reflect.Field;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 文件引用自动追踪拦截器
 * 扫描实体中 @FileRef 注解的字段，自动维护 sys_file_reference 引用关系
 */
@Slf4j
@org.springframework.stereotype.Component
public class FileRefInterceptor implements InnerInterceptor, ApplicationContextAware {

    private FileReferenceMapper fileReferenceMapper;
    private final Map<Class<?>, List<FileRefField>> fieldCache = new ConcurrentHashMap<>();

    @Override
    public void setApplicationContext(ApplicationContext ctx) {
        try {
            this.fileReferenceMapper = ctx.getBean(FileReferenceMapper.class);
        } catch (Exception e) {
            log.debug("FileRefInterceptor 初始化失败，文件引用追踪未激活: {}", e.getMessage());
        }
    }

    @Override
    public void beforeUpdate(Executor executor, MappedStatement ms, Object parameter) {
        if (fileReferenceMapper == null) return;
        if (ms.getSqlCommandType() != SqlCommandType.UPDATE) return;
        if (!(parameter instanceof Map)) return;

        Object entity = extractEntityFromMap(parameter);
        if (entity == null) return;

        List<FileRefField> refFields = getAnnotatedFields(entity.getClass());
        if (refFields.isEmpty()) return;

        Long entityId = getEntityId(entity);
        if (entityId == null) return;

        String tableName = getTableName(entity.getClass());

        if (isLogicalDelete(entity)) {
            handleDelete(tableName, entityId, refFields);
        } else {
            handleUpdate(tableName, entityId, refFields, entity);
        }
    }

    /**
     * INSERT 后处理（由 MybatisInterceptor 或 ApplicationEvent 监听调用）
     */
    public void processAfterInsert(Object entity) {
        if (fileReferenceMapper == null) return;

        List<FileRefField> refFields = getAnnotatedFields(entity.getClass());
        if (refFields.isEmpty()) return;

        Long entityId = getEntityId(entity);
        if (entityId == null) return;

        String tableName = getTableName(entity.getClass());

        for (FileRefField frf : refFields) {
            String url = getStringValue(entity, frf.field);
            if (isFileUrl(url)) {
                String refTable = frf.table.isEmpty() ? tableName : frf.table;
                Integer fileId = fileReferenceMapper.selectFileIdByUrl(url);
                if (fileId != null) {
                    doBindRef(fileId, refTable, entityId, frf.name, url);
                }
            }
        }
    }

    // ==================== 核心逻辑 ====================

    private void handleDelete(String tableName, Long entityId, List<FileRefField> refFields) {
        for (FileRefField frf : refFields) {
            String refTable = frf.table.isEmpty() ? tableName : frf.table;
            LambdaQueryWrapper<FileReference> qw = new LambdaQueryWrapper<FileReference>()
                    .eq(FileReference::getRefTable, refTable)
                    .eq(FileReference::getRefId, entityId)
                    .eq(FileReference::getRefField, frf.name);
            List<FileReference> refs = fileReferenceMapper.selectList(qw);
            for (FileReference ref : refs) {
                fileReferenceMapper.deleteById(ref.getId());
                fileReferenceMapper.decrementRefCount(ref.getFileId());
            }
        }
    }

    private void handleUpdate(String tableName, Long entityId, List<FileRefField> refFields, Object newEntity) {
        // 通过原生SQL查旧实体（同一事务内可见当前数据）
        Map<String, Object> oldRow = fileReferenceMapper.selectEntityById(tableName, entityId);
        if (oldRow == null) return;

        for (FileRefField frf : refFields) {
            String oldUrl = getMapValue(oldRow, frf.field);
            String newUrl = getStringValue(newEntity, frf.field);

            if (Objects.equals(oldUrl, newUrl)) continue;

            String refTable = frf.table.isEmpty() ? tableName : frf.table;

            // 解绑旧文件
            if (isFileUrl(oldUrl)) {
                Integer oldFileId = fileReferenceMapper.selectFileIdByUrl(oldUrl);
                if (oldFileId != null) {
                    doUnbindRef(refTable, entityId, frf.name, oldFileId);
                }
            }

            // 绑定新文件
            if (isFileUrl(newUrl)) {
                Integer newFileId = fileReferenceMapper.selectFileIdByUrl(newUrl);
                if (newFileId != null) {
                    doBindRef(newFileId, refTable, entityId, frf.name, newUrl);
                }
            }
        }
    }

    // ==================== SQL 操作 ====================

    private void doBindRef(Integer fileId, String refTable, Long refId, String refField, String fileUrl) {
        LambdaQueryWrapper<FileReference> qw = new LambdaQueryWrapper<FileReference>()
                .eq(FileReference::getFileId, fileId)
                .eq(FileReference::getRefTable, refTable)
                .eq(FileReference::getRefId, refId)
                .eq(FileReference::getRefField, refField);
        if (fileReferenceMapper.selectCount(qw) > 0) return;

        FileReference ref = new FileReference();
        ref.setFileId(fileId);
        ref.setFileUrl(fileUrl);
        ref.setRefTable(refTable);
        ref.setRefId(refId);
        ref.setRefField(refField);
        ref.setCreateTime(new Date());
        fileReferenceMapper.insert(ref);
        fileReferenceMapper.incrementRefCount(fileId);
    }

    private void doUnbindRef(String refTable, Long refId, String refField, Integer fileId) {
        LambdaQueryWrapper<FileReference> qw = new LambdaQueryWrapper<FileReference>()
                .eq(FileReference::getRefTable, refTable)
                .eq(FileReference::getRefId, refId)
                .eq(FileReference::getRefField, refField);
        List<FileReference> refs = fileReferenceMapper.selectList(qw);
        for (FileReference ref : refs) {
            fileReferenceMapper.deleteById(ref.getId());
            fileReferenceMapper.decrementRefCount(ref.getFileId());
        }
    }

    /**
     * 从 Map 中获取字段值（兼容驼峰和下划线命名）
     */
    private String getMapValue(Map<String, Object> row, String fieldName) {
        Object val = row.get(fieldName);
        if (val != null) return val.toString();
        // 尝试驼峰转下划线
        String snake = camelToSnake(fieldName);
        val = row.get(snake);
        return val != null ? val.toString() : null;
    }

    private String camelToSnake(String camel) {
        StringBuilder sb = new StringBuilder();
        for (char c : camel.toCharArray()) {
            if (Character.isUpperCase(c)) {
                if (!sb.isEmpty()) sb.append('_');
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    // ==================== 工具方法 ====================

    private boolean isFileUrl(String url) {
        return url != null && !url.isEmpty() && url.contains("/common/file/");
    }

    private boolean isLogicalDelete(Object entity) {
        try {
            Field f = findField(entity.getClass(), "isDeleted");
            if (f != null) {
                f.setAccessible(true);
                Object val = f.get(entity);
                return Integer.valueOf(1).equals(val);
            }
        } catch (Exception ignored) {}
        return false;
    }

    private Long getEntityId(Object entity) {
        try {
            // 优先找 @TableId 注解的字段
            Class<?> current = entity.getClass();
            while (current != null && current != Object.class) {
                for (Field field : current.getDeclaredFields()) {
                    if (field.isAnnotationPresent(TableId.class)) {
                        field.setAccessible(true);
                        Object val = field.get(entity);
                        if (val instanceof Number) return ((Number) val).longValue();
                    }
                }
                current = current.getSuperclass();
            }
            // fallback: 找名为 id 的字段
            Field idField = findField(entity.getClass(), "id");
            if (idField != null) {
                idField.setAccessible(true);
                Object val = idField.get(entity);
                if (val instanceof Number) return ((Number) val).longValue();
            }
        } catch (Exception ignored) {}
        return null;
    }

    private String getStringValue(Object entity, String fieldName) {
        try {
            Field field = findField(entity.getClass(), fieldName);
            if (field != null) {
                field.setAccessible(true);
                Object val = field.get(entity);
                return val != null ? val.toString() : null;
            }
        } catch (Exception ignored) {}
        return null;
    }

    private Field findField(Class<?> clazz, String name) {
        Class<?> c = clazz;
        while (c != null && c != Object.class) {
            try {
                return c.getDeclaredField(name);
            } catch (NoSuchFieldException e) {
                c = c.getSuperclass();
            }
        }
        return null;
    }

    private String getTableName(Class<?> clazz) {
        TableName ann = clazz.getAnnotation(TableName.class);
        return ann != null ? ann.value() : clazz.getSimpleName();
    }

    private List<FileRefField> getAnnotatedFields(Class<?> clazz) {
        return fieldCache.computeIfAbsent(clazz, c -> {
            List<FileRefField> list = new ArrayList<>();
            Class<?> current = c;
            while (current != null && current != Object.class) {
                for (Field field : current.getDeclaredFields()) {
                    FileRef ann = field.getAnnotation(FileRef.class);
                    if (ann != null) {
                        String table = ann.table();
                        String refField = ann.field().isEmpty() ? field.getName() : ann.field();
                        list.add(new FileRefField(field.getName(), table, refField));
                    }
                }
                current = current.getSuperclass();
            }
            return list;
        });
    }

    private Object extractEntityFromMap(Object parameter) {
        if (!(parameter instanceof Map)) return null;
        Map<?, ?> map = (Map<?, ?>) parameter;
        // MyBatis-Plus 默认使用 "et" 或 "param1" 作为实体参数名
        Object entity = map.get("et");
        if (entity == null) entity = map.get("param1");
        if (entity == null) {
            // 尝试找到第一个非基本类型的值
            for (Object val : map.values()) {
                if (val != null && !val.getClass().isPrimitive() &&
                    !(val instanceof String) && !(val instanceof Number) && !(val instanceof Boolean)) {
                    return val;
                }
            }
        }
        return entity;
    }

    private static class FileRefField {
        final String name;   // Java 字段名
        final String table;  // 注解指定的表名
        final String field;  // 注解指定的引用字段名

        FileRefField(String name, String table, String field) {
            this.name = name;
            this.table = table;
            this.field = field;
        }
    }
}
