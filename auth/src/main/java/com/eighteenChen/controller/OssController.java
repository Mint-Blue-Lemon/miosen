package com.eighteenChen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.security.annotation.LoginRequired;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.storage.FileStorageFactory;
import com.eighteenChen.storage.FileStorageStrategy;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 兼容旧前端的 OSS 直传凭证接口。
 *
 * 存储配置统一由 system 服务维护的 sys_upload_config 提供，本接口只做适配，
 * 不再读取 Nacos 中的 oss.access-id/oss.access-key，避免双配置源不一致。
 */
@Slf4j
@RestController
@Tag(name = "文件管理")
public class OssController {

    private final FileStorageFactory fileStorageFactory;

    public OssController(FileStorageFactory fileStorageFactory) {
        this.fileStorageFactory = fileStorageFactory;
    }

    @LoginRequired
    @Operation(summary = "获取 OSS 上传凭证（兼容入口）")
    @RequestMapping("/oss/policy")
    public Result policy() {
        FileStorageStrategy strategy;
        try {
            strategy = fileStorageFactory.getDefaultStrategy();
        } catch (RuntimeException e) {
            log.error("读取默认存储配置失败", e);
            return Result.error(Constants.CODE_500, "读取存储配置失败，请检查默认上传配置");
        }
        if (!strategy.supportsDirectUpload()) {
            return Result.error(Constants.CODE_400, "当前存储方式不支持直传，请使用 /file/upload");
        }
        Map<String, String> policy;
        try {
            Long userId = SecurityUtils.getUserId();
            policy = strategy.generateUploadPolicy(null, userId == null ? 0L : userId);
        } catch (RuntimeException e) {
            log.error("生成 OSS 直传凭证失败", e);
            return Result.error(Constants.CODE_500,
                    "生成上传凭证失败：" + (e.getMessage() == null ? "请检查存储配置" : e.getMessage()));
        }
        if (policy == null || policy.isEmpty()) {
            return Result.error(Constants.CODE_500, "生成上传凭证失败：存储服务未返回凭证");
        }
        return Result.success(new LinkedHashMap<>(policy));
    }
}
