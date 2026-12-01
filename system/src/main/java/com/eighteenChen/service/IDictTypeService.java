package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.ManagementEntity.DictType;
import com.eighteenChen.ManagementEntity.dto.DictTypeSaveDTO;

/**
 * 字典类型服务接口
 */
public interface IDictTypeService extends IService<DictType> {
    boolean saveDictType(DictTypeSaveDTO request);

    boolean removeDictType(Long id);
}
