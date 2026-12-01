package com.eighteenChen.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.eighteenChen.ManagementEntity.DictData;
import com.eighteenChen.ManagementEntity.dto.DictDataSaveDTO;

import java.util.List;

/**
 * 字典数据服务接口
 */
public interface IDictDataService extends IService<DictData> {

    boolean saveDictData(DictDataSaveDTO request);

    boolean removeDictData(Long id);

    /**
     * 根据字典类型查询数据列表
     */
    List<DictData> findByType(String type);

    /**
     * 根据字典类型查询树形数据
     */
    List<DictData> findTreeByType(String type);
}
