package com.eighteenChen.storage;

import cn.hutool.core.io.FileUtil;
import com.eighteenChen.ManagementEntity.UploadConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 本地磁盘存储
 */
@Slf4j
public class LocalFileStorage implements FileStorageStrategy {

    private final UploadConfig config;
    private final Path basePath;

    public LocalFileStorage(UploadConfig config, Path basePath) {
        this.config = config;
        this.basePath = basePath;
    }

    @Override
    public String upload(MultipartFile file, String fileUUID, Long userId) throws IOException {
        Files.createDirectories(basePath);
        file.transferTo(basePath.resolve(fileUUID));

        // 构造访问URL：使用配置的 domain，没有则用默认
        String domain = config.getDomain();
        if (domain == null || domain.isEmpty()) {
            // 相对路径由当前前端域名反向代理到 Gateway，避免把访问者的 localhost 写入文件地址。
            domain = "/common";
        }
        if (!domain.endsWith("/")) domain += "/";
        return domain + "file/download/" + fileUUID;
    }

    @Override
    public void delete(String fileUrl) {
        if (fileUrl == null || fileUrl.isEmpty()) return;
        String fileName = fileUrl.substring(fileUrl.lastIndexOf('/') + 1);
        File imgDir = basePath.toFile();
        if (imgDir.exists()) {
            File target = new File(imgDir, fileName);
            if (target.exists()) {
                FileUtil.del(target);
                return;
            }
            File[] userDirs = imgDir.listFiles(File::isDirectory);
            if (userDirs != null) {
                for (File userDir : userDirs) {
                    target = new File(userDir, fileName);
                    if (target.exists()) {
                        FileUtil.del(target);
                        return;
                    }
                }
            }
        }
    }

    @Override
    public String getType() {
        return "local";
    }
}
