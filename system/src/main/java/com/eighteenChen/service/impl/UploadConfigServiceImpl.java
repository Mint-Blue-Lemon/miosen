package com.eighteenChen.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.ManagementEntity.UploadConfig;
import com.eighteenChen.ManagementEntity.dto.UploadConfigSaveDTO;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.mapper.UploadConfigMapper;
import com.eighteenChen.service.IUploadConfigService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 上传配置服务实现类
 */
@Service
public class UploadConfigServiceImpl extends ServiceImpl<UploadConfigMapper, UploadConfig> implements IUploadConfigService {

    @Override
    public UploadConfig getDefaultConfig() {
        LambdaQueryWrapper<UploadConfig> queryWrapper = new LambdaQueryWrapper<UploadConfig>()
                .eq(UploadConfig::getIsDefault, 1)
                .eq(UploadConfig::getStatus, 0)
                .orderByDesc(UploadConfig::getId)
                .last("LIMIT 1");
        return getOne(queryWrapper, false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public UploadConfig saveOrUpdateConfig(UploadConfigSaveDTO request) {
        UploadConfig config = BeanConvert.to(UploadConfigSaveDTO.class, UploadConfig.class, request);
        if (request.getId() != null) {
            UploadConfig existing = getById(request.getId());
            if (existing == null) {
                throw new ValidationException("上传配置不存在");
            }
            if (StrUtil.isBlank(request.getAccessKey())) {
                config.setAccessKey(existing.getAccessKey());
            }
            if (StrUtil.isBlank(request.getSecretKey())) {
                config.setSecretKey(existing.getSecretKey());
            }
            if (config.getVersion() == null) {
                config.setVersion(existing.getVersion());
            }
        }

        boolean saved = saveOrUpdate(config);
        if (!saved) {
            throw new ValidationException("上传配置保存失败，请稍后重试");
        }
        if (Integer.valueOf(1).equals(config.getIsDefault())) {
            setDefaultConfig(config.getId());
        }
        return getById(config.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setDefaultConfig(Long id) {
        UploadConfig config = getById(id);
        if (config == null) {
            throw new ValidationException("上传配置不存在");
        }
        if (!Integer.valueOf(0).equals(config.getStatus())) {
            throw new ValidationException("停用的上传配置不能设为默认");
        }

        lambdaUpdate()
                .set(UploadConfig::getIsDefault, 0)
                .eq(UploadConfig::getIsDefault, 1)
                .update();
        config.setIsDefault(1);
        if (!updateById(config)) {
            throw new ValidationException("上传配置已被其他操作更新，请刷新后重试");
        }
    }
}
