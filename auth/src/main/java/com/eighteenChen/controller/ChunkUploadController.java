package com.eighteenChen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.IdUtil;
import cn.hutool.crypto.SecureUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.eighteenChen.Common.Files;
import com.eighteenChen.ManagementEntity.UploadConfig;
import com.eighteenChen.entity.UploadChunk;
import com.eighteenChen.framework.common.exception.ServiceException;
import com.eighteenChen.framework.common.redis.RedisKeys;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.security.annotation.LoginRequired;
import com.eighteenChen.mapper.ChunkUploadMapper;
import com.eighteenChen.mapper.FileMapper;
import com.eighteenChen.storage.FileStorageFactory;
import jakarta.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 分片上传控制器。
 *
 * <p>上传任务先在 Redis 保存用户、租户和文件元数据，数据库记录再保存每个分片。
 * 所有后续操作都必须通过这两层归属校验，避免只凭 uploadId 读取或删除其他用户的分片。</p>
 */
@RestController
@RequestMapping("/file/chunk")
@Tag(name = "分片上传")
public class ChunkUploadController {

    private static final long SESSION_TTL_HOURS = 24L;
    private static final int MAX_FILE_NAME_LENGTH = 500;
    private static final int MAX_TOTAL_CHUNKS = 1_000_000;

    @Value("${sys.upload.chunk-dir:${java.io.tmpdir:/tmp}/miosen-chunks}")
    private String chunkDir;

    @Value("${sys.upload.chunk-threshold:10485760}")
    private long chunkThreshold;

    @Value("${sys.upload.chunk-size:5242880}")
    private long chunkSize;

    @Resource
    private ChunkUploadMapper chunkUploadMapper;

    @Resource
    private FileMapper fileMapper;

    @Resource
    private RedisUtils redisUtils;

    @Resource
    private TenantProperties tenantProperties;

    @Resource
    private FileStorageFactory fileStorageFactory;

    /** 初始化分片上传。 */
    @LoginRequired
    @Operation(summary = "初始化分片上传")
    @PostMapping("/init")
    public Result initUpload(@RequestBody InitRequest request) {
        Long userId = requireUserId();
        Long tenantId = currentTenantId();
        String fileName = normalizeFileName(request == null ? null : request.getFileName());
        long fileSize = request == null ? 0L : request.getFileSize();
        int totalChunks = calculateTotalChunks(fileSize);

        String uploadId = IdUtil.fastSimpleUUID();
        Path uploadPath = uploadDirectory(uploadId);
        ensureWritableDirectory(uploadPath);

        UploadSession session = new UploadSession(uploadId, userId, tenantId, fileName,
                fileSize, totalChunks, chunkSize);
        redisUtils.setEx(RedisKeys.fileChunkSession(uploadId), JSON.toJSONString(session),
                SESSION_TTL_HOURS, TimeUnit.HOURS);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("uploadId", uploadId);
        result.put("chunkSize", chunkSize);
        result.put("totalChunks", totalChunks);
        result.put("fileName", fileName);
        result.put("fileSize", fileSize);
        return Result.success(result);
    }

    /** 上传单个分片，重复上传同一分片视为重试并覆盖原分片。 */
    @LoginRequired
    @Operation(summary = "上传文件分片")
    @PostMapping("/upload")
    public Result uploadChunk(@RequestParam String uploadId,
                               @RequestParam int chunkIndex,
                               @RequestParam int totalChunks,
                               @RequestParam String fileName,
                               @RequestParam long fileSize,
                               @RequestParam MultipartFile file) throws IOException {
        Long userId = requireUserId();
        Long tenantId = currentTenantId();
        UploadSession session = requireSession(uploadId, userId, tenantId);
        validateRequestMetadata(session, fileName, fileSize, totalChunks);
        validateChunkIndex(session, chunkIndex);
        if (file == null || file.isEmpty()) {
            throw new ServiceException(Constants.CODE_400, "分片内容不能为空");
        }
        long expectedSize = expectedChunkSize(session, chunkIndex);
        if (file.getSize() != expectedSize) {
            throw new ServiceException(Constants.CODE_400,
                    "分片大小不正确，期望 " + expectedSize + " 字节，实际 " + file.getSize() + " 字节");
        }

        Path targetPath = chunkPath(uploadId, chunkIndex);
        Path temporaryPath = targetPath.resolveSibling(targetPath.getFileName() + ".uploading");
        ensureWritableDirectory(targetPath.getParent());
        try (InputStream chunkInput = file.getInputStream()) {
            java.nio.file.Files.copy(chunkInput, temporaryPath, StandardCopyOption.REPLACE_EXISTING);
        }
        try {
            java.nio.file.Files.move(temporaryPath, targetPath,
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException ignored) {
            java.nio.file.Files.move(temporaryPath, targetPath, StandardCopyOption.REPLACE_EXISTING);
        }

        UploadChunk existing = selectChunk(uploadId, userId, tenantId, chunkIndex);
        if (existing == null) {
            UploadChunk chunk = new UploadChunk();
            fillChunk(chunk, session, chunkIndex, targetPath, file.getSize());
            chunkUploadMapper.insert(chunk);
        } else {
            fillChunk(existing, session, chunkIndex, targetPath, file.getSize());
            chunkUploadMapper.updateById(existing);
        }

        long uploaded = countChunks(uploadId, userId, tenantId);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("chunkIndex", chunkIndex);
        result.put("uploaded", uploaded);
        result.put("totalChunks", session.totalChunks());
        result.put("completed", uploaded >= session.totalChunks());
        return Result.success(result);
    }

    /** 查询已上传的分片列表，用于断点续传。 */
    @LoginRequired
    @Operation(summary = "查询已上传分片")
    @GetMapping("/uploaded/{uploadId}")
    public Result getUploadedChunks(@PathVariable String uploadId) {
        Long userId = requireUserId();
        Long tenantId = currentTenantId();
        UploadSession session = requireSession(uploadId, userId, tenantId);
        List<UploadChunk> chunks = selectChunks(uploadId, userId, tenantId);
        List<Integer> indices = chunks.stream()
                .map(UploadChunk::getChunkIndex)
                .filter(index -> index != null && index >= 0 && index < session.totalChunks())
                .sorted()
                .collect(Collectors.toList());
        return Result.success(Map.of("uploaded", indices));
    }

    /** 合并分片。 */
    @LoginRequired
    @Operation(summary = "合并文件分片")
    @PostMapping("/merge")
    public Result mergeChunks(@RequestBody MergeRequest request) throws IOException {
        Long userId = requireUserId();
        Long tenantId = currentTenantId();
        String uploadId = request == null ? null : request.getUploadId();
        UploadSession session = requireSession(uploadId, userId, tenantId);
        if (request != null && request.getFileName() != null && !request.getFileName().isBlank()) {
            validateSameFileName(session, request.getFileName());
        }
        if (request != null && request.getFileSize() > 0 && request.getFileSize() != session.fileSize()) {
            throw new ServiceException(Constants.CODE_400, "文件大小与初始化信息不一致");
        }

        List<UploadChunk> chunks = selectChunks(uploadId, userId, tenantId);
        if (chunks.size() != session.totalChunks()) {
            throw new ServiceException(Constants.CODE_400,
                    "分片不完整，已上传 " + chunks.size() + "/" + session.totalChunks());
        }
        chunks.sort(Comparator.comparing(UploadChunk::getChunkIndex));
        for (int index = 0; index < session.totalChunks(); index++) {
            UploadChunk chunk = chunks.get(index);
            if (!Objects.equals(chunk.getChunkIndex(), index)) {
                throw new ServiceException(Constants.CODE_400, "分片序号不连续，无法合并");
            }
            Path path = validateStoredChunkPath(chunk, uploadId, index);
            if (!java.nio.file.Files.isRegularFile(path)
                    || java.nio.file.Files.size(path) != expectedChunkSize(session, index)) {
                throw new ServiceException(Constants.CODE_1103, "分片文件不存在或大小不正确，请重新上传");
            }
        }

        String ext = FileUtil.extName(session.fileName());
        String mergedFileName = IdUtil.fastSimpleUUID() + (ext.isBlank() ? "" : "." + ext);
        Path baseDirectory = baseDirectory();
        Path mergedPath = baseDirectory.resolve(mergedFileName).normalize();
        if (!mergedPath.startsWith(baseDirectory)) {
            throw new ServiceException(Constants.CODE_400, "合并文件路径不合法");
        }

        try {
            mergeToFile(chunks, mergedPath, session);
            long actualSize = java.nio.file.Files.size(mergedPath);
            if (actualSize != session.fileSize()) {
                throw new ServiceException(Constants.CODE_400,
                        "合并后的文件大小不正确，期望 " + session.fileSize() + " 字节，实际 " + actualSize + " 字节");
            }

            File mergedFile = mergedPath.toFile();
            String md5 = SecureUtil.md5(mergedFile);
            MultipartFile multipartFile = new DiskFileMultipartFile(mergedFile, mergedFileName);
            UploadConfig storageConfig = fileStorageFactory.getDefaultConfig();
            String url = fileStorageFactory.getStrategy(storageConfig).upload(multipartFile, mergedFileName, userId);

            Files fileEntity = new Files();
            fileEntity.setName(session.fileName());
            fileEntity.setType(ext);
            fileEntity.setSize(toKilobytes(actualSize));
            fileEntity.setUrl(url);
            fileEntity.setMd5(md5);
            fileEntity.setStorageConfigId(storageConfig.getId());
            fileEntity.setIsDelete(false);
            fileEntity.setEnable(true);
            fileEntity.setRefCount(0);
            fileEntity.setTenantId(tenantId);
            fileMapper.insert(fileEntity);

            cleanupChunks(session, userId, tenantId);
            return Result.success(Map.of(
                    "url", url,
                    "fileId", fileEntity.getId(),
                    "fileName", session.fileName(),
                    "fileSize", actualSize
            ));
        } finally {
            FileUtil.del(mergedPath.toFile());
        }
    }

    /** 取消上传并清理当前用户自己的分片。 */
    @LoginRequired
    @Operation(summary = "取消分片上传")
    @DeleteMapping("/cancel/{uploadId}")
    public Result cancelUpload(@PathVariable String uploadId) {
        Long userId = requireUserId();
        Long tenantId = currentTenantId();
        UploadSession session = requireSession(uploadId, userId, tenantId);
        cleanupChunks(session, userId, tenantId);
        return Result.success();
    }

    /** 获取分片配置。 */
    @LoginRequired
    @Operation(summary = "获取分片上传配置")
    @GetMapping("/config")
    public Result getConfig() {
        requireUserId();
        return Result.success(Map.of(
                "chunkThreshold", chunkThreshold,
                "chunkSize", chunkSize
        ));
    }

    private Long requireUserId() {
        Long userId = SecurityUtils.getUserId();
        if (userId == null || userId <= 0) {
            throw new ServiceException(Constants.CODE_401, "用户未登录");
        }
        return userId;
    }

    private Long currentTenantId() {
        return tenantProperties.isEnabled() ? TenantUtils.requireTenantId() : null;
    }

    private UploadSession requireSession(String uploadId, Long userId, Long tenantId) {
        String safeUploadId = validateUploadId(uploadId);
        String payload = redisUtils.get(RedisKeys.fileChunkSession(safeUploadId));
        UploadSession session = parseSession(payload);
        if (session == null) {
            List<UploadChunk> chunks = selectChunks(safeUploadId, userId, tenantId);
            if (chunks.isEmpty()) {
                throw new ServiceException(Constants.CODE_1103, "上传任务不存在或已过期");
            }
            UploadChunk first = chunks.getFirst();
            String fileName = normalizeFileName(first.getFileName());
            session = new UploadSession(safeUploadId, first.getUserId(), first.getTenantId(),
                    fileName, value(first.getFileSize()), intValue(first.getTotalChunks()), chunkSize);
            redisUtils.setEx(RedisKeys.fileChunkSession(safeUploadId), JSON.toJSONString(session),
                    SESSION_TTL_HOURS, TimeUnit.HOURS);
        }
        if (!Objects.equals(session.userId(), userId)
                || (tenantProperties.isEnabled() && !Objects.equals(session.tenantId(), tenantId))) {
            throw new ServiceException(Constants.CODE_403, "无权操作该上传任务");
        }
        return session;
    }

    private UploadSession parseSession(String payload) {
        if (payload == null || payload.isBlank()) {
            return null;
        }
        try {
            JSONObject object = JSON.parseObject(payload);
            return new UploadSession(
                    validateUploadId(object.getString("uploadId")),
                    object.getLongValue("userId"),
                    object.getLong("tenantId"),
                    normalizeFileName(object.getString("fileName")),
                    object.getLongValue("fileSize"),
                    intValue(object.getInteger("totalChunks")),
                    value(object.getLong("chunkSize")));
        } catch (RuntimeException exception) {
            throw new ServiceException(Constants.CODE_1103, "上传任务信息已损坏或已过期");
        }
    }

    private List<UploadChunk> selectChunks(String uploadId, Long userId, Long tenantId) {
        LambdaQueryWrapper<UploadChunk> wrapper = new LambdaQueryWrapper<UploadChunk>()
                .eq(UploadChunk::getUploadId, validateUploadId(uploadId))
                .eq(UploadChunk::getUserId, userId)
                .orderByAsc(UploadChunk::getChunkIndex);
        if (tenantProperties.isEnabled()) {
            wrapper.eq(UploadChunk::getTenantId, tenantId);
        }
        return chunkUploadMapper.selectList(wrapper);
    }

    private UploadChunk selectChunk(String uploadId, Long userId, Long tenantId, int chunkIndex) {
        LambdaQueryWrapper<UploadChunk> wrapper = new LambdaQueryWrapper<UploadChunk>()
                .eq(UploadChunk::getUploadId, validateUploadId(uploadId))
                .eq(UploadChunk::getUserId, userId)
                .eq(UploadChunk::getChunkIndex, chunkIndex)
                .last("LIMIT 1");
        if (tenantProperties.isEnabled()) {
            wrapper.eq(UploadChunk::getTenantId, tenantId);
        }
        return chunkUploadMapper.selectOne(wrapper);
    }

    private long countChunks(String uploadId, Long userId, Long tenantId) {
        LambdaQueryWrapper<UploadChunk> wrapper = new LambdaQueryWrapper<UploadChunk>()
                .eq(UploadChunk::getUploadId, validateUploadId(uploadId))
                .eq(UploadChunk::getUserId, userId);
        if (tenantProperties.isEnabled()) {
            wrapper.eq(UploadChunk::getTenantId, tenantId);
        }
        return chunkUploadMapper.selectCount(wrapper);
    }

    private void cleanupChunks(UploadSession session, Long userId, Long tenantId) {
        LambdaQueryWrapper<UploadChunk> wrapper = new LambdaQueryWrapper<UploadChunk>()
                .eq(UploadChunk::getUploadId, validateUploadId(session.uploadId()))
                .eq(UploadChunk::getUserId, userId);
        if (tenantProperties.isEnabled()) {
            wrapper.eq(UploadChunk::getTenantId, tenantId);
        }
        chunkUploadMapper.delete(wrapper);
        FileUtil.del(uploadDirectory(session.uploadId()).toFile());
        redisUtils.delete(RedisKeys.fileChunkSession(session.uploadId()));
    }

    private void fillChunk(UploadChunk chunk, UploadSession session, int chunkIndex,
                           Path path, long actualChunkSize) {
        chunk.setTenantId(session.tenantId());
        chunk.setUploadId(session.uploadId());
        chunk.setChunkIndex(chunkIndex);
        chunk.setTotalChunks(session.totalChunks());
        chunk.setFileName(session.fileName());
        chunk.setFileSize(session.fileSize());
        chunk.setChunkSize(actualChunkSize);
        chunk.setFilePath(path.toAbsolutePath().normalize().toString());
        chunk.setUserId(session.userId());
    }

    private void mergeToFile(List<UploadChunk> chunks, Path mergedPath,
                             UploadSession session) throws IOException {
        ensureWritableDirectory(mergedPath.getParent());
        try (RandomAccessFile merged = new RandomAccessFile(mergedPath.toFile(), "rw")) {
            byte[] buffer = new byte[8192];
            for (int index = 0; index < chunks.size(); index++) {
                Path path = validateStoredChunkPath(chunks.get(index), session.uploadId(), index);
                try (InputStream input = new FileInputStream(path.toFile())) {
                    int read;
                    while ((read = input.read(buffer)) >= 0) {
                        if (read > 0) {
                            merged.write(buffer, 0, read);
                        }
                    }
                }
            }
        }
    }

    private Path validateStoredChunkPath(UploadChunk chunk, String uploadId, int chunkIndex) {
        Path expected = chunkPath(uploadId, chunkIndex);
        if (chunk.getFilePath() == null
                || !expected.equals(Path.of(chunk.getFilePath()).toAbsolutePath().normalize())) {
            throw new ServiceException(Constants.CODE_1103, "分片存储路径不合法，请重新上传");
        }
        return expected;
    }

    /**
     * 确保分片目录存在且可写。
     *
     * <p>容器内工作目录通常不可写，因此默认分片目录要落在可写位置；
     * 目录创建失败时给出明确错误，避免写分片时抛出难以定位的 FileNotFoundException。</p>
     */
    private void ensureWritableDirectory(Path directory) {
        if (directory == null) {
            throw new ServiceException(Constants.CODE_500, "分片存储目录未配置");
        }
        try {
            java.nio.file.Files.createDirectories(directory);
        } catch (IOException e) {
            throw new ServiceException(Constants.CODE_500, "分片存储目录不可用，请检查 sys.upload.chunk-dir 配置");
        }
        if (!java.nio.file.Files.isWritable(directory)) {
            throw new ServiceException(Constants.CODE_500, "分片存储目录不可写，请检查 sys.upload.chunk-dir 配置");
        }
    }

    private Path baseDirectory() {
        return Path.of(chunkDir).toAbsolutePath().normalize();
    }

    private Path uploadDirectory(String uploadId) {
        String safeUploadId = validateUploadId(uploadId);
        Path base = baseDirectory();
        Path directory = base.resolve(safeUploadId).normalize();
        if (!directory.startsWith(base)) {
            throw new ServiceException(Constants.CODE_400, "上传目录不合法");
        }
        return directory;
    }

    private Path chunkPath(String uploadId, int chunkIndex) {
        Path directory = uploadDirectory(uploadId);
        Path path = directory.resolve(Integer.toString(chunkIndex)).normalize();
        if (!path.getParent().equals(directory)) {
            throw new ServiceException(Constants.CODE_400, "分片路径不合法");
        }
        return path;
    }

    private String validateUploadId(String uploadId) {
        if (uploadId == null || !uploadId.matches("[A-Za-z0-9_-]{16,128}")) {
            throw new ServiceException(Constants.CODE_400, "上传任务ID不合法");
        }
        return uploadId;
    }

    private String normalizeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            throw new ServiceException(Constants.CODE_400, "文件名不能为空");
        }
        String normalized = fileName.replace('\\', '/');
        int separator = normalized.lastIndexOf('/');
        normalized = separator >= 0 ? normalized.substring(separator + 1) : normalized;
        if (normalized.isBlank() || ".".equals(normalized) || "..".equals(normalized)
                || normalized.length() > MAX_FILE_NAME_LENGTH) {
            throw new ServiceException(Constants.CODE_400, "文件名不合法");
        }
        return normalized;
    }

    private int calculateTotalChunks(long fileSize) {
        if (fileSize <= 0) {
            throw new ServiceException(Constants.CODE_400, "文件大小必须大于0");
        }
        if (chunkSize <= 0) {
            throw new ServiceException(Constants.CODE_500, "分片大小配置不正确");
        }
        long total = (fileSize - 1L) / chunkSize + 1L;
        if (total > MAX_TOTAL_CHUNKS || total > Integer.MAX_VALUE) {
            throw new ServiceException(Constants.CODE_1102, "文件分片数量过多");
        }
        return (int) total;
    }

    private void validateRequestMetadata(UploadSession session, String fileName,
                                         long fileSize, int totalChunks) {
        validateSameFileName(session, fileName);
        if (fileSize != session.fileSize() || totalChunks != session.totalChunks()) {
            throw new ServiceException(Constants.CODE_400, "上传参数与初始化信息不一致");
        }
    }

    private void validateSameFileName(UploadSession session, String fileName) {
        if (!session.fileName().equals(normalizeFileName(fileName))) {
            throw new ServiceException(Constants.CODE_400, "文件名与初始化信息不一致");
        }
    }

    private void validateChunkIndex(UploadSession session, int chunkIndex) {
        if (chunkIndex < 0 || chunkIndex >= session.totalChunks()) {
            throw new ServiceException(Constants.CODE_400, "分片序号不合法");
        }
    }

    private long expectedChunkSize(UploadSession session, int chunkIndex) {
        validateChunkIndex(session, chunkIndex);
        long offset = session.chunkSize() * (long) chunkIndex;
        return Math.min(session.chunkSize(), session.fileSize() - offset);
    }

    private long toKilobytes(long bytes) {
        return bytes <= 0 ? 0L : (bytes - 1L) / 1024L + 1L;
    }

    private long value(Long value) {
        if (value == null || value <= 0) {
            throw new ServiceException(Constants.CODE_1103, "上传任务元数据不完整");
        }
        return value;
    }

    private int intValue(Integer value) {
        if (value == null || value <= 0 || value > MAX_TOTAL_CHUNKS) {
            throw new ServiceException(Constants.CODE_1103, "上传任务元数据不完整");
        }
        return value;
    }

    private static class UploadSession {
        private String uploadId;
        private Long userId;
        private Long tenantId;
        private String fileName;
        private long fileSize;
        private int totalChunks;
        private long chunkSize;

        public UploadSession() {
        }

        private UploadSession(String uploadId, Long userId, Long tenantId, String fileName,
                              long fileSize, int totalChunks, long chunkSize) {
            this.uploadId = uploadId;
            this.userId = userId;
            this.tenantId = tenantId;
            this.fileName = fileName;
            this.fileSize = fileSize;
            this.totalChunks = totalChunks;
            this.chunkSize = chunkSize;
        }

        public String getUploadId() { return uploadId; }
        public Long getUserId() { return userId; }
        public Long getTenantId() { return tenantId; }
        public String getFileName() { return fileName; }
        public long getFileSize() { return fileSize; }
        public int getTotalChunks() { return totalChunks; }
        public long getChunkSize() { return chunkSize; }

        String uploadId() { return uploadId; }
        Long userId() { return userId; }
        Long tenantId() { return tenantId; }
        String fileName() { return fileName; }
        long fileSize() { return fileSize; }
        int totalChunks() { return totalChunks; }
        long chunkSize() { return chunkSize; }
    }

    @lombok.Data
    public static class InitRequest {
        private String fileName;
        private long fileSize;
    }

    @lombok.Data
    public static class MergeRequest {
        private String uploadId;
        private String fileName;
        private long fileSize;
    }

    /** File -> MultipartFile 适配器。 */
    private static class DiskFileMultipartFile implements MultipartFile {
        private final File file;
        private final String name;

        DiskFileMultipartFile(File file, String name) {
            this.file = file;
            this.name = name;
        }

        @Override public String getName() { return "file"; }
        @Override public String getOriginalFilename() { return name; }
        @Override public String getContentType() { return "application/octet-stream"; }
        @Override public boolean isEmpty() { return file.length() == 0; }
        @Override public long getSize() { return file.length(); }
        @Override public byte[] getBytes() throws IOException { return java.nio.file.Files.readAllBytes(file.toPath()); }
        @Override public InputStream getInputStream() throws IOException { return new FileInputStream(file); }
        @Override public void transferTo(File dest) throws IOException, IllegalStateException {
            java.nio.file.Files.copy(file.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
