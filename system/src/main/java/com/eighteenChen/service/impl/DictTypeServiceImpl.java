package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eighteenChen.ManagementEntity.DictData;
import com.eighteenChen.ManagementEntity.DictType;
import com.eighteenChen.ManagementEntity.dto.DictTypeSaveDTO;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.mapper.DictDataMapper;
import com.eighteenChen.mapper.DictTypeMapper;
import com.eighteenChen.service.IDictTypeService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 字典类型服务实现类
 */
@Service
public class DictTypeServiceImpl extends ServiceImpl<DictTypeMapper, DictType> implements IDictTypeService {

    private final DictDataMapper dictDataMapper;

    public DictTypeServiceImpl(DictDataMapper dictDataMapper) {
        this.dictDataMapper = dictDataMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveDictType(DictTypeSaveDTO request) {
        DictType data = BeanConvert.to(DictTypeSaveDTO.class, DictType.class, request);
        data.setName(data.getName().trim());
        data.setType(data.getType().trim());
        if (data.getDataType() != null) data.setDataType(data.getDataType().toUpperCase());
        if (data.getId() == null) {
            if (baseMapper.selectCount(new LambdaQueryWrapper<DictType>().eq(DictType::getType, data.getType())) > 0) {
                throw new ValidationException("字典类型已存在");
            }
            if (!save(data)) throw new ValidationException("字典类型保存失败，请重试");
        } else {
            DictType existing = getById(data.getId());
            if (existing == null) throw new ValidationException("字典类型不存在或已删除");
            if (!existing.getType().equals(data.getType())) {
                throw new ValidationException("字典类型编码创建后不可修改");
            }
            if (data.getVersion() == null) data.setVersion(existing.getVersion());
            if (!updateById(data)) throw new ValidationException("字典类型已被修改，请刷新后重试");
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeDictType(Long id) {
        DictType existing = getById(id);
        if (existing == null) throw new ValidationException("字典类型不存在或已删除");
        if (dictDataMapper.selectCount(new LambdaQueryWrapper<DictData>().eq(DictData::getType, existing.getType())) > 0) {
            throw new ValidationException("该字典下仍有数据，请先删除字典数据");
        }
        if (!removeById(id)) throw new ValidationException("字典类型已被修改或删除，请刷新后重试");
        return true;
    }
}
