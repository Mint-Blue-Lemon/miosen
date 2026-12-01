package com.eighteenChen.framework.web.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.eighteenChen.Common.FileReference;
import com.eighteenChen.Common.Files;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import com.eighteenChen.mapper.FileMapper;
import com.eighteenChen.mapper.FileReferenceMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.File;
import java.util.Date;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RefreshScope
public class FileReferenceService implements ApplicationContextAware {

    private FileReferenceMapper fileReferenceMapper;
    private FileMapper fileMapper;
    /** 运行时获取，避免 Utils → Common 编译期循环依赖 */
    private Object fileStorageFactory;

    @Value("${sys.file.gc-strategy:delay}")
    private String gcStrategy;

    @Value("${sys.file.gc-delay-days:7}")
    private int gcDelayDays;

    @Override
    public void setApplicationContext(ApplicationContext ctx) {
        this.fileReferenceMapper = ctx.getBean(FileReferenceMapper.class);
        try {
            this.fileMapper = ctx.getBean(FileMapper.class);
        } catch (Exception e) {
            log.debug("FileMapper 不可用，文件GC功能将受限");
        }
        try {
            this.fileStorageFactory = ctx.getBean("fileStorageFactory");
        } catch (Exception e) {
            log.debug("FileStorageFactory 不可用，云存储GC将受限");
        }
    }

    @Transactional
    public void bindRef(Integer fileId, String refTable, Long refId, String refField, String fileUrl) {
        LambdaQueryWrapperX<FileReference> qw = new LambdaQueryWrapperX<FileReference>()
                .eq(FileReference::getFileId, fileId)
                .eq(FileReference::getRefTable, refTable)
                .eq(FileReference::getRefId, refId)
                .eq(FileReference::getRefField, refField);
        if (fileReferenceMapper.selectCount(qw) > 0) {
            return;
        }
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

    @Transactional
    public void unbindRef(String refTable, Long refId, String refField) {
        LambdaQueryWrapperX<FileReference> qw = new LambdaQueryWrapperX<FileReference>()
                .eq(FileReference::getRefTable, refTable)
                .eq(FileReference::getRefId, refId)
                .eq(FileReference::getRefField, refField);
        List<FileReference> refs = fileReferenceMapper.selectList(qw);
        for (FileReference ref : refs) {
            fileReferenceMapper.deleteById(ref.getId());
            fileReferenceMapper.decrementRefCount(ref.getFileId());
        }
    }

    @Transactional
    public void replaceRef(String refTable, Long refId, String refField, String oldFileUrl, String newFileUrl) {
        if (oldFileUrl != null && oldFileUrl.equals(newFileUrl)) {
            return;
        }
        // 解绑旧文件
        if (oldFileUrl != null && !oldFileUrl.isEmpty()) {
            Integer oldFileId = fileReferenceMapper.selectFileIdByUrl(oldFileUrl);
            if (oldFileId != null) {
                unbindRef(refTable, refId, refField);
            }
        }
        // 绑定新文件
        if (newFileUrl != null && !newFileUrl.isEmpty()) {
            Integer newFileId = fileReferenceMapper.selectFileIdByUrl(newFileUrl);
            if (newFileId != null) {
                bindRef(newFileId, refTable, refId, refField, newFileUrl);
            }
        }
    }

    @Transactional
    public void unbindByFileId(Integer fileId) {
        LambdaQueryWrapperX<FileReference> qw = new LambdaQueryWrapperX<FileReference>()
                .eq(FileReference::getFileId, fileId);
        fileReferenceMapper.delete(qw);
        if (fileMapper != null) {
            fileMapper.update(null, new LambdaUpdateWrapper<Files>()
                    .eq(Files::getId, fileId)
                    .set(Files::getRefCount, 0));
        }
    }

    public List<Map<String, Object>> getFileReferences(Integer fileId) {
        return fileReferenceMapper.selectReferencesByFileId(fileId);
    }

    @Transactional
    public int cleanupOrphanFiles() {
        if ("never".equalsIgnoreCase(gcStrategy) || fileMapper == null) {
            return 0;
        }
        LambdaQueryWrapperX<Files> qw = new LambdaQueryWrapperX<Files>()
                .eq(Files::getRefCount, 0)
                .eq(Files::getIsDelete, false)
                .eq(Files::getIsDeleted, 0);
        if ("delay".equalsIgnoreCase(gcStrategy)) {
            Date cutoff = new Date(System.currentTimeMillis() - (long) gcDelayDays * 24 * 60 * 60 * 1000);
            qw.le(Files::getUpdateTime, cutoff);
        }
        List<Files> orphans = fileMapper.selectList(qw);
        if (orphans.isEmpty()) return 0;

        // 按 storageConfigId 分组，支持批量删除
        Map<Long, List<Files>> groupByConfig = new java.util.HashMap<>();
        for (Files file : orphans) {
            Long configId = file.getStorageConfigId() != null ? file.getStorageConfigId() : 0L;
            groupByConfig.computeIfAbsent(configId, k -> new java.util.ArrayList<>()).add(file);
        }

        int count = 0;
        for (Map.Entry<Long, List<Files>> entry : groupByConfig.entrySet()) {
            Long configId = entry.getKey();
            List<Files> files = entry.getValue();
            try {
                count += deleteBatchByConfig(configId, files);
            } catch (Exception e) {
                log.warn("批量删除异常，降级逐个删除: configId={}, count={}", configId, files.size(), e);
                for (Files file : files) {
                    try {
                        deleteSingleFile(file);
                        fileMapper.update(null, new LambdaUpdateWrapper<Files>()
                                .eq(Files::getId, file.getId())
                                .set(Files::getIsDelete, true));
                        count++;
                    } catch (Exception ex) {
                        log.warn("清理文件失败: id={}, url={}", file.getId(), file.getUrl(), ex);
                    }
                }
            }
        }
        if (count > 0) {
            log.info("文件GC完成，清理了 {} 个无引用文件（策略：{}）", count, gcStrategy);
        }
        return count;
    }

    /**
     * 按存储配置批量删除文件
     */
    private int deleteBatchByConfig(Long configId, List<Files> files) {
        List<String> urls = new java.util.ArrayList<>();
        for (Files f : files) {
            if (f.getUrl() != null && !f.getUrl().isEmpty()) {
                urls.add(f.getUrl());
            }
        }
        if (urls.isEmpty()) return 0;

        // 获取存储策略并批量删除
        Object strategy = getStrategyByConfigId(configId);
        if (strategy != null) {
            try {
                // 优先调用 deleteBatch
                java.lang.reflect.Method deleteBatch = strategy.getClass()
                        .getMethod("deleteBatch", java.util.List.class);
                deleteBatch.invoke(strategy, urls);
            } catch (NoSuchMethodException e) {
                // 没有 deleteBatch 则逐个删除
                try {
                    java.lang.reflect.Method delete = strategy.getClass().getMethod("delete", String.class);
                    for (String url : urls) {
                        try {
                            delete.invoke(strategy, url);
                        } catch (Exception ex) {
                            log.warn("单文件删除失败: url={}", url, ex);
                        }
                    }
                } catch (Exception ex) {
                    log.warn("获取delete方法失败", ex);
                }
            } catch (Exception e) {
                log.warn("批量删除调用失败", e);
            }
        } else {
            // 降级本地删除
            for (String url : urls) {
                deleteLocalFile(url);
            }
        }

        // 标记DB
        List<Integer> ids = files.stream().map(Files::getId).collect(java.util.stream.Collectors.toList());
        fileMapper.update(null, new LambdaUpdateWrapper<Files>()
                .in(Files::getId, ids)
                .set(Files::getIsDelete, true));
        return files.size();
    }

    /**
     * 获取存储策略（反射调用 FileStorageFactory）
     */
    private Object getStrategyByConfigId(Long configId) {
        if (fileStorageFactory == null) return null;
        try {
            if (configId != null && configId > 0) {
                java.lang.reflect.Method getStrategy = fileStorageFactory.getClass()
                        .getMethod("getStrategy", Long.class);
                return getStrategy.invoke(fileStorageFactory, configId);
            } else {
                java.lang.reflect.Method getDefault = fileStorageFactory.getClass()
                        .getMethod("getDefaultStrategy");
                return getDefault.invoke(fileStorageFactory);
            }
        } catch (Exception e) {
            log.warn("获取存储策略失败: configId={}", configId, e);
            return null;
        }
    }

    /**
     * 单文件删除（降级用）
     */
    private void deleteSingleFile(Files file) {
        String url = file.getUrl();
        if (url == null || url.isEmpty()) return;

        Object strategy = getStrategyByConfigId(file.getStorageConfigId());
        if (strategy != null) {
            try {
                java.lang.reflect.Method delete = strategy.getClass().getMethod("delete", String.class);
                delete.invoke(strategy, url);
                return;
            } catch (Exception e) {
                log.warn("策略删除失败，降级本地: url={}", url, e);
            }
        }
        deleteLocalFile(url);
    }

    private void deleteLocalFile(String url) {
        String fileName = url.substring(url.lastIndexOf('/') + 1);
        File imgDir = new File(new File("").getAbsolutePath() + "\\Common\\src\\main\\resources\\img\\");
        if (imgDir.exists()) {
            File[] userDirs = imgDir.listFiles(File::isDirectory);
            if (userDirs != null) {
                for (File userDir : userDirs) {
                    File target = new File(userDir, fileName);
                    if (target.exists()) {
                        cn.hutool.core.io.FileUtil.del(target);
                        return;
                    }
                }
            }
        }
    }
}
