package com.eighteenChen.storage;

import com.eighteenChen.ManagementEntity.UploadConfig;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 文件存储策略接口
 *
 * 两种上传模式：
 * 1. 服务器中转上传（local）：前端 → 服务器 → 写磁盘 → 返回URL
 * 2. 前端直传（oss/cos/minio）：前端获取policy → 直传云存储 → 告知服务器记录URL
 */
public interface FileStorageStrategy {

    /**
     * 服务器中转上传（仅 local 策略使用）
     * @param file 文件
     * @param fileUUID 文件唯一标识（含扩展名）
     * @param userId 上传用户ID
     * @return 文件访问URL
     */
    String upload(MultipartFile file, String fileUUID, Long userId) throws IOException;

    /**
     * 生成前端直传凭证（oss/cos/minio 策略使用）
     * @param fileUUID 文件唯一标识
     * @param userId 上传用户ID
     * @return 凭证Map（host, policy, signature, dir 等），前端据此直传
     */
    default Map<String, String> generateUploadPolicy(String fileUUID, Long userId) {
        return null;
    }

    /**
     * 是否支持前端直传
     */
    default boolean supportsDirectUpload() {
        return false;
    }

    /**
     * 根据直传参数构造最终访问URL
     * @param fileUUID 文件唯一标识
     * @param userId 上传用户ID
     * @return 文件访问URL
     */
    default String buildFileUrl(String fileUUID, Long userId) {
        return null;
    }

    /**
     * 删除单个文件
     */
    void delete(String fileUrl);

    /**
     * 批量删除文件（默认逐个删除，云存储可覆盖为批量API）
     */
    default void deleteBatch(List<String> fileUrls) {
        for (String url : fileUrls) {
            delete(url);
        }
    }

    /**
     * 存储类型标识
     */
    String getType();
}
