package com.eighteenChen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.AuthEntity.ApiKey;
import com.eighteenChen.AuthEntity.dto.ApiKeyCreateDTO;
import com.eighteenChen.AuthEntity.dto.ApiKeyDTO;
import com.eighteenChen.AuthEntity.dto.ApiKeyUpdateDTO;
import com.eighteenChen.AuthEntity.query.ApiKeyQueryVO;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.service.ApiKeyService;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import java.util.Date;
import java.util.List;

/**
 * API密钥管理接口
 */
@RestController
@Slf4j
@RequestMapping("/auth/api-key")
@Tag(name = "API 密钥管理")
public class ApiKeyController {

    @Resource
    private ApiKeyService apiKeyService;

    /**
     * 创建密钥
     */
    @Operation(summary = "创建 API 密钥")
    @PostMapping("/create")
    public Result<ApiKeyDTO> createKey(@RequestBody ApiKeyCreateDTO request) {
        ApiKey apiKey = BeanConvert.to(ApiKeyCreateDTO.class, ApiKey.class, request);
        return Result.success(toApiKeyDTO(apiKeyService.createKey(apiKey), true));
    }

    /**
     * 批量生成密钥
     */
    @Operation(summary = "批量生成 API 密钥")
    @PostMapping("/batch")
    public Result<List<ApiKeyDTO>> batchCreate(@RequestBody BatchCreateRequest request) {
        List<ApiKey> keys = apiKeyService.batchCreate(
                request.getCount(),
                request.getKeyNamePrefix(),
                request.getRoleId(),
                request.getRoleFlag(),
                request.getExpireTime(),
                request.getDescription()
        );
        return Result.success(keys.stream().map(key -> toApiKeyDTO(key, true)).toList());
    }

    /**
     * 验证密钥（供Gateway和其他服务调用）
     * 返回密钥绑定的角色信息
     */
    @Operation(summary = "验证 API 密钥")
    @PostMapping("/validate")
    public Result<ApiKeyDTO> validateKey(@RequestBody ValidateRequest request) {
        ApiKey apiKey = apiKeyService.validateKey(request.getKeySecret());
        if (apiKey == null) {
            return Result.error(401, "密钥无效或已过期");
        }
        return Result.success(toApiKeyDTO(apiKey, false));
    }

    /**
     * 分页查询密钥列表
     */
    @Operation(summary = "分页查询 API 密钥")
    @GetMapping("/list")
    public Result<Page<ApiKeyDTO>> listKeys(@Valid ApiKeyQueryVO query) {
        return Result.success(toApiKeyDtoPage(apiKeyService.listKeys(query.getPageNum(), query.getPageSize(), query.getKeyName(), query.getStatus()), false));
    }

    /**
     * 查询单个密钥详情
     */
    @Operation(summary = "查询 API 密钥详情")
    @GetMapping("/{id}")
    public Result<ApiKeyDTO> getKey(@PathVariable Long id) {
        ApiKey apiKey = apiKeyService.getById(id);
        if (apiKey == null) {
            return Result.error(404, "密钥不存在");
        }
        return Result.success(toApiKeyDTO(apiKey, false));
    }

    /**
     * 更新密钥（名称、描述、过期时间等，不允许修改密钥值）
     */
    @Operation(summary = "修改 API 密钥")
    @PutMapping("/update")
    public Result<ApiKeyDTO> updateKey(@RequestBody ApiKeyUpdateDTO request) {
        ApiKey apiKey = BeanConvert.to(ApiKeyUpdateDTO.class, ApiKey.class, request);
        return Result.success(toApiKeyDTO(apiKeyService.updateKey(apiKey), false));
    }

    /**
     * 删除密钥
     */
    @Operation(summary = "删除 API 密钥")
    @DeleteMapping("/{id}")
    public Result<Boolean> deleteKey(@PathVariable Long id) {
        return Result.success(apiKeyService.deleteKey(id));
    }

    /**
     * 停用密钥
     */
    @Operation(summary = "停用 API 密钥")
    @PutMapping("/{id}/disable")
    public Result<Boolean> disableKey(@PathVariable Long id) {
        return Result.success(apiKeyService.toggleStatus(id, 1));
    }

    /**
     * 启用密钥
     */
    @Operation(summary = "启用 API 密钥")
    @PutMapping("/{id}/enable")
    public Result<Boolean> enableKey(@PathVariable Long id) {
        return Result.success(apiKeyService.toggleStatus(id, 0));
    }

    // ==================== 请求体 DTO ====================

    @Data
    public static class BatchCreateRequest {
        private int count;
        private String keyNamePrefix;
        private Long roleId;
        private String roleFlag;
        private Date expireTime;
        private String description;
    }

    @Data
    public static class ValidateRequest {
        private String keySecret;
    }

    private Page<ApiKeyDTO> toApiKeyDtoPage(Page<ApiKey> page, boolean includeSecret) {
        Page<ApiKeyDTO> dtoPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        dtoPage.setRecords(page.getRecords().stream().map(item -> toApiKeyDTO(item, includeSecret)).toList());
        return dtoPage;
    }

    private ApiKeyDTO toApiKeyDTO(ApiKey apiKey, boolean includeSecret) {
        ApiKeyDTO dto = BeanConvert.to(ApiKey.class, ApiKeyDTO.class, apiKey);
        if (!includeSecret) {
            dto.setKeySecret(null);
        }
        return dto;
    }
}
