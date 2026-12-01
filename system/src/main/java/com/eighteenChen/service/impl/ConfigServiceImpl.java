package com.eighteenChen.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.ManagementEntity.Config;
import com.eighteenChen.ManagementEntity.dto.ConfigSaveDTO;
import com.eighteenChen.ManagementEntity.query.ConfigQueryVO;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.pojo.PageResult;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.mapper.ConfigMapper;
import com.eighteenChen.service.IConfigService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 系统配置服务实现类
 */
@Service
public class ConfigServiceImpl extends ServiceImpl<ConfigMapper, Config> implements IConfigService {

    private final RedisUtils redisUtils;

    public ConfigServiceImpl(RedisUtils redisUtils) {
        this.redisUtils = redisUtils;
    }

    @Override
    public String getValueByKey(String key) {
        String cacheKey = RedisKeys.sysConfig(key);
        String value = redisUtils.get(cacheKey);
        if (StrUtil.isNotBlank(value)) {
            return value;
        }
        Config config = baseMapper.selectActiveByKey(key);
        if (config != null && StrUtil.isNotBlank(config.getValue())) {
            redisUtils.setEx(cacheKey, config.getValue(), 30, TimeUnit.MINUTES);
            return config.getValue();
        }
        return null;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveOrUpdateConfig(ConfigSaveDTO request) {
        Config config = BeanConvert.to(ConfigSaveDTO.class, Config.class, request);
        config.setName(config.getName().trim());
        config.setKey(config.getKey().trim());

        if (config.getType() != null) {
            config.setType(config.getType().trim().toUpperCase());
        }
        Config existing = resolveExistingConfig(request, config);
        if (existing != null) {
            config.setId(existing.getId());
            if (config.getVersion() == null) {
                config.setVersion(existing.getVersion());
            }
        }
        boolean saved = existing == null ? save(config) : updateById(config);
        if (!saved) {
            throw new ValidationException("系统配置已被修改或删除，请刷新后重试");
        }
        invalidateConfigCacheAfterCommit(existing == null ? null : existing.getKey(), config.getKey());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeConfig(Long id) {
        Config existing = getById(id);
        if (existing == null) {
            return false;
        }
        boolean removed = removeById(id);
        if (removed) {
            invalidateConfigCacheAfterCommit(existing.getKey());
        }
        return removed;
    }

    @Override
    public void refreshCache() {
        Set<String> keys = redisUtils.scanKeys("cache:config:*");
        if (keys != null && !keys.isEmpty()) {
            redisUtils.deleteRawKeys(keys);
        }
    }

    @Override
    public PageResult<Config> pageConfig(ConfigQueryVO query) {
        return baseMapper.selectPage(query);
    }

    private Config resolveExistingConfig(ConfigSaveDTO request, Config config) {
        if (request.getId() != null) {
            Config existing = getById(request.getId());
            if (existing == null) {
                throw new ValidationException("系统配置不存在");
            }
            if (!existing.getKey().equals(config.getKey())) {
                throw new ValidationException("配置键创建后不可修改");
            }
            return existing;
        }
        if (baseMapper.selectByKey(config.getKey()) != null) {
            throw new ValidationException("配置键已存在，请编辑已有配置");
        }
        return null;
    }

    private void invalidateConfigCacheAfterCommit(String... configKeys) {
        Set<String> uniqueKeys = new LinkedHashSet<>();
        for (String configKey : configKeys) {
            if (StrUtil.isNotBlank(configKey)) {
                uniqueKeys.add(configKey);
            }
        }
        if (uniqueKeys.isEmpty()) {
            return;
        }
        Runnable action = () -> uniqueKeys.forEach(key -> redisUtils.delete(RedisKeys.sysConfig(key)));
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            action.run();
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                action.run();
            }
        });
    }
}
