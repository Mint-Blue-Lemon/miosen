package com.eighteenChen.storage;

import com.aliyun.oss.ClientException;
import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.OSSException;
import com.aliyun.oss.common.utils.BinaryUtil;
import com.aliyun.oss.model.MatchMode;
import com.aliyun.oss.model.ObjectMetadata;
import com.aliyun.oss.model.PolicyConditions;
import com.eighteenChen.ManagementEntity.UploadConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

/**
 * 阿里云OSS存储（前端直传模式）
 */
@Slf4j
public class OssFileStorage implements FileStorageStrategy {

    private final UploadConfig config;

    public OssFileStorage(UploadConfig config) {
        this.config = config;
    }

    /**
     * 服务端中转上传：兼容仍调用 /file/upload 的客户端（头像、富文本、旧版页面等）。
     * 新客户端仍可通过 generateUploadPolicy 走前端直传，两种模式共用同一 objectKey 规则。
     */
    @Override
    public String upload(MultipartFile file, String fileUUID, Long userId) throws IOException {
        String endpoint = config.getEndpoint();
        String accessKey = config.getAccessKey();
        String secretKey = config.getSecretKey();
        String bucket = config.getBucket();
        assertConfigured(endpoint, accessKey, secretKey, bucket);

        String objectKey = buildObjectKey(config.getBasePath(), fileUUID, userId);
        OSS ossClient = new OSSClientBuilder().build(endpoint, accessKey, secretKey);
        try (InputStream in = file.getInputStream()) {
            ObjectMetadata metadata = new ObjectMetadata();
            metadata.setContentLength(file.getSize());
            if (file.getContentType() != null && !file.getContentType().isBlank()) {
                metadata.setContentType(file.getContentType());
            }
            metadata.setCacheControl("public, max-age=31536000");
            ossClient.putObject(bucket, objectKey, in, metadata);
            log.info("OSS 服务端上传成功: bucket={}, key={}, size={}", bucket, objectKey, file.getSize());
        } catch (OSSException | ClientException e) {
            log.error("OSS 服务端上传失败: bucket={}, key={}", bucket, objectKey, e);
            throw new IOException("OSS 上传失败: " + e.getMessage(), e);
        } finally {
            ossClient.shutdown();
        }

        String domain = config.getDomain();
        if (domain != null && !domain.isBlank()) {
            if (!domain.endsWith("/")) domain += "/";
            return domain + objectKey;
        }
        return "https://" + bucket + "." + endpoint + "/" + objectKey;
    }

    @Override
    public boolean supportsDirectUpload() {
        return true;
    }

    @Override
    public Map<String, String> generateUploadPolicy(String fileUUID, Long userId) {
        String endpoint = config.getEndpoint();
        String accessKey = config.getAccessKey();
        String secretKey = config.getSecretKey();
        String bucket = config.getBucket();
        String basePath = config.getBasePath();
        String domain = config.getDomain();

        assertConfigured(endpoint, accessKey, secretKey, bucket);

        if (basePath == null || basePath.isEmpty()) {
            basePath = "miosen/";
        }
        if (!basePath.endsWith("/")) basePath += "/";

        String dateDir = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        String dir = basePath + dateDir + "/" + userId + "/";
        String objectKey = buildObjectKey(basePath, fileUUID, userId);

        String host;
        if (domain != null && !domain.isEmpty()) {
            host = domain.endsWith("/") ? domain.substring(0, domain.length() - 1) : domain;
        } else {
            host = "https://" + bucket + "." + endpoint;
        }

        OSS ossClient = new OSSClientBuilder().build(endpoint, accessKey, secretKey);
        try {
            long expireTime = 30;
            long expireEndTime = System.currentTimeMillis() + expireTime * 1000;
            Date expiration = new Date(expireEndTime);

            PolicyConditions policyConds = new PolicyConditions();
            policyConds.addConditionItem(PolicyConditions.COND_CONTENT_LENGTH_RANGE, 0, 1048576000);
            policyConds.addConditionItem(MatchMode.StartWith, PolicyConditions.COND_KEY, dir);

            String postPolicy = ossClient.generatePostPolicy(expiration, policyConds);
            String encodedPolicy = BinaryUtil.toBase64String(postPolicy.getBytes(StandardCharsets.UTF_8));
            String postSignature = ossClient.calculatePostSignature(postPolicy);

            Map<String, String> respMap = new LinkedHashMap<>();
            respMap.put("accessId", accessKey);
            respMap.put("policy", encodedPolicy);
            respMap.put("signature", postSignature);
            respMap.put("dir", dir);
            respMap.put("objectKey", objectKey);
            respMap.put("host", host);
            respMap.put("expire", String.valueOf(expireEndTime / 1000));
            return respMap;
        } finally {
            ossClient.shutdown();
        }
    }

    /**
     * 直传凭证前校验配置完整性，避免上层只拿到 null 后提示"生成上传凭证失败"。
     * 常见失败原因：存储配置未启用、AK/SK 不完整、Bucket 不属于当前账号或 AK 未授予 OSS 权限。
     */
    private void assertConfigured(String endpoint, String accessKey, String secretKey, String bucket) {
        List<String> missing = new ArrayList<>();
        if (endpoint == null || endpoint.isBlank()) missing.add("endpoint");
        if (accessKey == null || accessKey.isBlank()) missing.add("accessKey");
        if (secretKey == null || secretKey.isBlank()) missing.add("secretKey");
        if (bucket == null || bucket.isBlank()) missing.add("bucket");
        if (!missing.isEmpty()) {
            throw new IllegalStateException("OSS 存储配置不完整，缺少: " + String.join(", ", missing));
        }
    }

    @Override
    public String buildFileUrl(String fileUUID, Long userId) {
        String domain = config.getDomain();
        String basePath = config.getBasePath();
        String endpoint = config.getEndpoint();
        String bucket = config.getBucket();

        if (basePath == null || basePath.isEmpty()) {
            basePath = "miosen/";
        }
        if (!basePath.endsWith("/")) basePath += "/";

        String objectKey = buildObjectKey(basePath, fileUUID, userId);

        if (domain != null && !domain.isEmpty()) {
            if (!domain.endsWith("/")) domain += "/";
            return domain + objectKey;
        }
        return "https://" + bucket + "." + endpoint + "/" + objectKey;
    }

    @Override
    public void delete(String fileUrl) {
        if (fileUrl == null || fileUrl.isEmpty()) return;

        String objectKey = extractObjectKey(fileUrl);
        if (objectKey == null) {
            log.warn("OSS删除失败：无法从URL提取objectKey, url={}", fileUrl);
            return;
        }

        OSS ossClient = createOssClient();
        try {
            if (ossClient.doesObjectExist(config.getBucket(), objectKey)) {
                ossClient.deleteObject(config.getBucket(), objectKey);
                log.info("OSS文件已删除: bucket={}, key={}", config.getBucket(), objectKey);
            } else {
                log.warn("OSS文件不存在，跳过删除: bucket={}, key={}", config.getBucket(), objectKey);
            }
        } catch (Exception e) {
            log.error("OSS删除异常: bucket={}, key={}", config.getBucket(), objectKey, e);
            throw new RuntimeException("OSS删除失败: " + fileUrl, e);
        } finally {
            ossClient.shutdown();
        }
    }

    @Override
    public void deleteBatch(List<String> fileUrls) {
        if (fileUrls == null || fileUrls.isEmpty()) return;

        List<String> objectKeys = new ArrayList<>();
        for (String url : fileUrls) {
            String key = extractObjectKey(url);
            if (key != null) {
                objectKeys.add(key);
            }
        }
        if (objectKeys.isEmpty()) return;

        OSS ossClient = createOssClient();
        try {
            // 阿里云 OSS 批量删除，每次最多1000个
            String bucket = config.getBucket();
            int batchSize = 1000;
            for (int i = 0; i < objectKeys.size(); i += batchSize) {
                List<String> batch = objectKeys.subList(i, Math.min(i + batchSize, objectKeys.size()));
                ossClient.deleteObjects(new com.aliyun.oss.model.DeleteObjectsRequest(bucket)
                        .withKeys(batch));
                log.info("OSS批量删除 {} 个文件", batch.size());
            }
        } catch (Exception e) {
            log.error("OSS批量删除异常", e);
            throw new RuntimeException("OSS批量删除失败", e);
        } finally {
            ossClient.shutdown();
        }
    }

    /**
     * 创建 OSS 客户端
     */
    private OSS createOssClient() {
        return new OSSClientBuilder().build(
                config.getEndpoint(),
                config.getAccessKey(),
                config.getSecretKey()
        );
    }

    /**
     * 统一 objectKey 生成规则，保证直传凭证的 dir/objectKey 与最终访问 URL 完全一致。
     */
    static String buildObjectKey(String basePath, String fileUUID, Long userId) {
        String normalizedBase = (basePath == null || basePath.isBlank()) ? "miosen/" : basePath;
        if (!normalizedBase.endsWith("/")) normalizedBase += "/";
        String dateDir = new SimpleDateFormat("yyyy-MM-dd").format(new Date());
        return normalizedBase + dateDir + "/" + userId + "/" + (fileUUID == null ? "" : fileUUID);
    }

    /**
     * 从URL中提取OSS objectKey
     */
    private String extractObjectKey(String fileUrl) {
        // 格式1: 自定义域名 https://domain/basePath/...
        String domain = config.getDomain();
        if (domain != null && !domain.isEmpty() && fileUrl.startsWith(domain)) {
            String prefix = domain.endsWith("/") ? domain : domain + "/";
            return fileUrl.substring(prefix.length());
        }
        // 格式2: 默认格式 https://bucket.endpoint/...
        String endpoint = config.getEndpoint();
        String bucket = config.getBucket();
        String prefix = "https://" + bucket + "." + endpoint + "/";
        if (fileUrl.startsWith(prefix)) {
            return fileUrl.substring(prefix.length());
        }
        return null;
    }

    @Override
    public String getType() {
        return "oss";
    }
}
