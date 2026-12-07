package com.eighteenChen.storage;

import com.eighteenChen.ManagementEntity.UploadConfig;
import com.eighteenChen.mapper.UploadConfigMapper;
import com.eighteenChen.framework.web.service.FileStorageCleanup;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.Map;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * 文件存储策略工厂
 */
@Component
public class FileStorageFactory implements FileStorageCleanup {

    @Resource
    private UploadConfigMapper uploadConfigMapper;
    private final Path defaultLocalRoot;

    public FileStorageFactory(@Value("${sys.file.local-path:./data/uploads}") String localPath) {
        this.defaultLocalRoot = Path.of(localPath).toAbsolutePath().normalize();
    }

    /** 策略构建器注册表 */
    private static final Map<String, Function<UploadConfig, FileStorageStrategy>> BUILDERS = new ConcurrentHashMap<>();

    static {
        BUILDERS.put("oss", OssFileStorage::new);
        // 后续扩展: BUILDERS.put("cos", CosFileStorage::new);
        // 后续扩展: BUILDERS.put("minio", MinioFileStorage::new);
    }

    /**
     * 缓存已创建的策略实例。配置由 system 服务维护，工厂每次拿到最新配置时
     * 通过版本号判断是否需要重建，避免服务进程长期持有旧的密钥或端点。
     */
    private final Map<Long, StrategyCacheEntry> strategyCache = new ConcurrentHashMap<>();

    /**
     * 获取默认存储配置
     */
    public UploadConfig getDefaultConfig() {
        UploadConfig config = selectDefault();
        return config != null ? config : new UploadConfig();
    }

    /**
     * 读取默认存储配置。
     *
     * <p>除 is_default 外还要排除已删除项并显式排序，避免历史脏数据（例如已删除的默认项）
     * 让存储策略退化成空配置；默认项缺失时回退到第一个可用配置，保证上传链路可用。</p>
     */
    private UploadConfig selectDefault() {
        UploadConfig config = uploadConfigMapper.selectOne(
                new LambdaQueryWrapper<UploadConfig>()
                        .eq(UploadConfig::getIsDefault, 1)
                        .eq(UploadConfig::getIsDeleted, 0)
                        .eq(UploadConfig::getStatus, 0)
                        .orderByAsc(UploadConfig::getId)
                        .last("LIMIT 1")
        );
        if (config != null) {
            return config;
        }
        return uploadConfigMapper.selectOne(
                new LambdaQueryWrapper<UploadConfig>()
                        .eq(UploadConfig::getIsDeleted, 0)
                        .eq(UploadConfig::getStatus, 0)
                        .orderByAsc(UploadConfig::getId)
                        .last("LIMIT 1")
        );
    }

    /**
     * 获取默认存储策略（is_default=1 的配置）
     */
    public FileStorageStrategy getDefaultStrategy() {
        UploadConfig config = getDefaultConfig();
        return getStrategy(config);
    }

    /**
     * 根据配置ID获取存储策略
     */
    public FileStorageStrategy getStrategy(Long configId) {
        if (configId == null) {
            return buildStrategy(new UploadConfig());
        }
        UploadConfig config = uploadConfigMapper.selectById(configId);
        return config == null ? buildStrategy(new UploadConfig()) : getStrategy(config);
    }

    /**
     * 根据配置获取存储策略
     */
    public FileStorageStrategy getStrategy(UploadConfig config) {
        if (config == null || config.getId() == null) {
            return buildStrategy(config == null ? new UploadConfig() : config);
        }
        Long configId = config.getId();
        Long version = config.getVersion();
        StrategyCacheEntry entry = strategyCache.compute(configId, (id, cached) -> {
            if (cached != null && Objects.equals(cached.version(), version)) {
                return cached;
            }
            return new StrategyCacheEntry(version, buildStrategy(config));
        });
        return entry.strategy();
    }

    /**
     * 根据存储类型创建策略实例（不走缓存）
     */
    public FileStorageStrategy buildStrategy(UploadConfig config) {
        String type = config.getStorageType() == null ? "local" : config.getStorageType().toLowerCase(Locale.ROOT);

        Function<UploadConfig, FileStorageStrategy> builder = BUILDERS.get(type);
        if (builder == null && "local".equals(type)) {
            return new LocalFileStorage(config, resolveLocalRoot(config));
        }
        if (builder == null) {
            throw new IllegalArgumentException("不支持的存储类型: " + type);
        }
        return builder.apply(config);
    }

    public Path resolveLocalRoot(UploadConfig config) {
        if (config != null && (config.getStorageType() == null || "local".equalsIgnoreCase(config.getStorageType()))
                && config.getLocalPath() != null && !config.getLocalPath().isBlank()) {
            return Path.of(config.getLocalPath()).toAbsolutePath().normalize();
        }
        return defaultLocalRoot;
    }

    /**
     * 注册新的存储策略构建器（供扩展模块调用）
     */
    public static void registerBuilder(String type, Function<UploadConfig, FileStorageStrategy> builder) {
        BUILDERS.put(type.toLowerCase(Locale.ROOT), builder);
    }

    @Override
    public void deleteBatch(Long configId, List<String> urls) {
        if (configId == null || configId <= 0) {
            // 无配置 ID 的文件来自内置本地策略，不随当前默认存储变化。
            getStrategy(new UploadConfig()).deleteBatch(urls);
            return;
        }
        UploadConfig config = uploadConfigMapper.selectById(configId);
        if (config == null) {
            throw new IllegalStateException("文件所属存储配置不存在，无法删除物理文件");
        }
        getStrategy(config).deleteBatch(urls);
    }

    private record StrategyCacheEntry(Long version, FileStorageStrategy strategy) {
    }
}
