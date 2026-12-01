package com.eighteenChen.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.eighteenChen.ManagementEntity.DictData;
import com.eighteenChen.ManagementEntity.DictType;
import com.eighteenChen.ManagementEntity.dto.DictDataSaveDTO;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.mapper.DictDataMapper;
import com.eighteenChen.mapper.DictTypeMapper;
import com.eighteenChen.service.IDictDataService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 字典数据服务实现类
 */
@Service
public class DictDataServiceImpl extends ServiceImpl<DictDataMapper, DictData> implements IDictDataService {

    private final DictTypeMapper dictTypeMapper;

    public DictDataServiceImpl(DictTypeMapper dictTypeMapper) {
        this.dictTypeMapper = dictTypeMapper;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveDictData(DictDataSaveDTO request) {
        DictData data = BeanConvert.to(DictDataSaveDTO.class, DictData.class, request);
        data.setType(data.getType().trim());
        data.setLabel(data.getLabel().trim());
        DictData existing = data.getId() == null ? null : getById(data.getId());
        if (data.getId() != null && existing == null) throw new ValidationException("字典数据不存在或已删除");
        if (existing != null && !existing.getType().equals(data.getType())) {
            throw new ValidationException("字典数据不能移动到其他字典类型");
        }
        DictType type = dictTypeMapper.selectOne(new LambdaQueryWrapper<DictType>().eq(DictType::getType, data.getType()));
        if (type == null) throw new ValidationException("所属字典类型不存在或已删除");
        if (existing == null) {
            if (!save(data)) throw new ValidationException("字典数据保存失败，请重试");
        } else {
            if (data.getVersion() == null) data.setVersion(existing.getVersion());
            if (!updateById(data)) throw new ValidationException("字典数据已被修改，请刷新后重试");
        }
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean removeDictData(Long id) {
        if (getById(id) == null) throw new ValidationException("字典数据不存在或已删除");
        if (baseMapper.selectCount(new LambdaQueryWrapper<DictData>().eq(DictData::getParentId, id)) > 0) {
            throw new ValidationException("该字典数据仍有子节点，请先删除子节点");
        }
        if (!removeById(id)) throw new ValidationException("字典数据已被修改或删除，请刷新后重试");
        return true;
    }

    @Override
    public List<DictData> findByType(String type) {
        LambdaQueryWrapper<DictData> queryWrapper = new LambdaQueryWrapper<DictData>()
                .eq(DictData::getType, type)
                .eq(DictData::getStatus, 0)
                .orderByAsc(DictData::getOrderNum);
        return list(queryWrapper);
    }

    @Override
    public List<DictData> findTreeByType(String type) {
        // 先检查字典类型是否为树形
        LambdaQueryWrapper<DictType> typeQuery = new LambdaQueryWrapper<DictType>()
                .eq(DictType::getType, type);
        DictType dictType = dictTypeMapper.selectOne(typeQuery);

        List<DictData> allData = findByType(type);

        if (dictType != null && "T".equals(dictType.getDataType())) {
            // 树形结构：递归构建
            return buildDictTree(allData, 0L);
        }
        // 平级列表直接返回
        return allData;
    }

    /**
     * 递归构建字典树
     */
    private List<DictData> buildDictTree(List<DictData> allData, Long parentId) {
        return allData.stream()
                .filter(data -> parentId.equals(data.getParentId()))
                .peek(data -> {
                    // 这里需要在DictData中添加children字段
                    // 暂时使用params来存储子节点
                    List<DictData> children = buildDictTree(allData, data.getId());
                    if (!children.isEmpty()) {
                        data.getParams().put("children", children);
                    }
                })
                .collect(Collectors.toList());
    }
}
