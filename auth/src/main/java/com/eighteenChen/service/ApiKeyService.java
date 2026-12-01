package com.eighteenChen.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.AuthEntity.ApiKey;
import com.eighteenChen.framework.common.exception.ValidationException;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.mapper.ApiKeyMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * API密钥管理服务
 */
@Service
@Slf4j
public class ApiKeyService {

    @Resource
    private ApiKeyMapper apiKeyMapper;

    /**
     * 创建单个密钥
     */
    public ApiKey createKey(ApiKey apiKey) {
        if (StrUtil.isBlank(apiKey.getKeyName())) {
            throw new ValidationException(Constants.CODE_700, "密钥名称不能为空");
        }
        if (StrUtil.isBlank(apiKey.getRoleFlag())) {
            throw new ValidationException(Constants.CODE_700, "角色标识不能为空");
        }

        apiKey.setKeySecret(IdUtil.fastSimpleUUID());
        apiKey.setStatus(0);
        apiKeyMapper.insert(apiKey);
        log.info("创建API密钥: name={}, role={}", apiKey.getKeyName(), apiKey.getRoleFlag());
        return apiKey;
    }

    /**
     * 批量生成密钥
     * @param count 数量
     * @param keyNamePrefix 名称前缀
     * @param roleId 角色ID
     * @param roleFlag 角色标识
     * @param expireTime 过期时间
     * @param description 描述
     */
    public List<ApiKey> batchCreate(int count, String keyNamePrefix, Long roleId,
                                     String roleFlag, Date expireTime, String description) {
        if (count <= 0 || count > 100) {
            throw new ValidationException(Constants.CODE_703, "批量生成数量需在1-100之间");
        }
        if (StrUtil.isBlank(roleFlag)) {
            throw new ValidationException(Constants.CODE_700, "角色标识不能为空");
        }

        List<ApiKey> keys = new ArrayList<>();
        for (int i = 1; i <= count; i++) {
            ApiKey apiKey = new ApiKey();
            apiKey.setKeyName(StrUtil.isBlank(keyNamePrefix) ? "API-Key-" + i : keyNamePrefix + "-" + i);
            apiKey.setKeySecret(IdUtil.fastSimpleUUID());
            apiKey.setRoleId(roleId);
            apiKey.setRoleFlag(roleFlag);
            apiKey.setStatus(0);
            apiKey.setExpireTime(expireTime);
            apiKey.setDescription(description);
            apiKeyMapper.insert(apiKey);
            keys.add(apiKey);
        }
        log.info("批量生成API密钥: count={}, role={}", count, roleFlag);
        return keys;
    }

    /**
     * 验证密钥（供其他服务调用）
     * @return 验证通过返回ApiKey，否则返回null
     */
    public ApiKey validateKey(String keySecret) {
        if (StrUtil.isBlank(keySecret)) {
            return null;
        }

        LambdaQueryWrapper<ApiKey> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(ApiKey::getKeySecret, keySecret)
               .eq(ApiKey::getStatus, 0)
               .eq(ApiKey::getIsDeleted, 0);
        ApiKey apiKey = apiKeyMapper.selectOne(wrapper);

        if (apiKey == null) {
            return null;
        }

        // 检查是否过期
        if (apiKey.getExpireTime() != null && apiKey.getExpireTime().before(new Date())) {
            log.warn("API密钥已过期: keyId={}", apiKey.getId());
            return null;
        }

        return apiKey;
    }

    /**
     * 分页查询密钥列表
     */
    public Page<ApiKey> listKeys(int pageNum, int pageSize, String keyName, Integer status) {
        Page<ApiKey> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<ApiKey> wrapper = new LambdaQueryWrapper<>();
        if (StrUtil.isNotBlank(keyName)) {
            wrapper.like(ApiKey::getKeyName, keyName);
        }
        if (status != null) {
            wrapper.eq(ApiKey::getStatus, status);
        }
        wrapper.orderByDesc(ApiKey::getCreateTime);
        return apiKeyMapper.selectPage(page, wrapper);
    }

    /**
     * 更新密钥
     */
    public ApiKey updateKey(ApiKey apiKey) {
        if (apiKey.getId() == null) {
            throw new ValidationException(Constants.CODE_700, "密钥ID不能为空");
        }
        // 不允许修改keySecret
        apiKey.setKeySecret(null);
        apiKeyMapper.updateById(apiKey);
        return apiKeyMapper.selectById(apiKey.getId());
    }

    /**
     * 删除密钥（逻辑删除）
     */
    public boolean deleteKey(Long id) {
        return apiKeyMapper.deleteById(id) > 0;
    }

    /**
     * 停用/启用密钥
     */
    public boolean toggleStatus(Long id, Integer status) {
        ApiKey apiKey = new ApiKey();
        apiKey.setId(id);
        apiKey.setStatus(status);
        return apiKeyMapper.updateById(apiKey) > 0;
    }

    /**
     * 根据ID查询
     */
    public ApiKey getById(Long id) {
        return apiKeyMapper.selectById(id);
    }
}
