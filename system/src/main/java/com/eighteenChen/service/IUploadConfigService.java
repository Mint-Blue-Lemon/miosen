package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.ManagementEntity.UploadConfig;
import com.eighteenChen.ManagementEntity.dto.UploadConfigSaveDTO;

/**
 * 上传配置服务接口
 */
public interface IUploadConfigService extends IService<UploadConfig> {

    /**
     * 获取默认上传配置
     */
    UploadConfig getDefaultConfig();

    /**
     * 保存上传配置。更新时未填写的凭据会保留服务端已有值。
     *
     * @return 保存后的完整配置（含数据库生成的 ID），调用方可直接用于回显或后续操作
     */
    UploadConfig saveOrUpdateConfig(UploadConfigSaveDTO request);

    /**
     * 设置唯一的默认上传配置。
     */
    void setDefaultConfig(Long id);
}
