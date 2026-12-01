package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.ManagementEntity.Config;
import com.eighteenChen.ManagementEntity.dto.ConfigSaveDTO;
import com.eighteenChen.ManagementEntity.query.ConfigQueryVO;
import com.eighteenChen.framework.common.pojo.PageResult;

/**
 * 系统配置服务接口
 */
public interface IConfigService extends IService<Config> {

    /**
     * 根据key获取配置值
     */
    String getValueByKey(String key);

    boolean saveOrUpdateConfig(ConfigSaveDTO request);

    boolean removeConfig(Long id);

    /**
     * 清理所有系统配置缓存，下一次读取时从数据库加载最新值。
     */
    void refreshCache();

    PageResult<Config> pageConfig(ConfigQueryVO query);
}
