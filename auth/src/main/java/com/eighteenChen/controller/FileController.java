package com.eighteenChen.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.io.FileUtil;
import com.eighteenChen.framework.common.util.BeanConvert;
import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.SecureUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.eighteenChen.Common.Files;
import com.eighteenChen.LoginUser;
import com.eighteenChen.framework.mybatis.query.LambdaQueryWrapperX;
import com.eighteenChen.Common.dto.FilePageDTO;
import com.eighteenChen.Common.dto.FileUpdateDTO;
import com.eighteenChen.ManagementEntity.UploadConfig;
import com.eighteenChen.framework.common.redis.RedisUtils;
import com.eighteenChen.framework.common.util.spring.TenantUtils;
import com.eighteenChen.framework.mybatis.config.TenantProperties;
import com.eighteenChen.framework.security.context.SecurityUtils;
import com.eighteenChen.framework.security.annotation.LoginRequired;
import com.eighteenChen.framework.common.response.Constants;
import com.eighteenChen.mapper.FileMapper;
import com.eighteenChen.framework.common.response.Result;
import com.eighteenChen.framework.web.service.FileReferenceService;
import com.eighteenChen.storage.FileStorageFactory;
import com.eighteenChen.storage.FileStorageStrategy;
import com.eighteenChen.framework.common.annotation.OperationLog;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.IOException;
import java.net.URLEncoder;
import java.util.Set;
import java.util.List;
import java.util.Map;

/**
 * 文件上传相关接口
 */
@Slf4j
@RestController
@RequestMapping("/file")
@RefreshScope
@Tag(name = "文件管理")
public class FileController {

    private static final Set<String> INLINE_TYPES = Set.of("image/png", "image/jpeg", "image/gif", "image/webp", "image/bmp");

    @Value("${sys.file.dedup-enabled:true}")
    private boolean dedupEnabled;

    @Resource
    private FileMapper fileMapper;

    @Autowired
    private RedisUtils redisUtils;

    @Autowired
    private FileReferenceService fileReferenceService;

    @Autowired
    private FileStorageFactory fileStorageFactory;

    @Autowired
    private TenantProperties tenantProperties;

    /**
     * 服务器中转上传（本地存储等不支持直传的策略）
     */
    @OperationLog(title = "文件管理", businessType = "INSERT")
    @LoginRequired
    @Operation(summary = "上传文件")
    @PostMapping("/upload")
    public String upload(@RequestParam MultipartFile file) throws IOException {
        Long userId = requireUserId();
        if (file == null || file.isEmpty()) {
            throw new com.eighteenChen.framework.common.exception.ServiceException(
                    Constants.CODE_400, "文件不能为空");
        }
        String originalFilename = safeFileName(file.getOriginalFilename());
        String type = FileUtil.extName(originalFilename);
        long size = file.getSize();
        String fileUUID = IdUtil.fastSimpleUUID() + (StrUtil.isBlank(type) ? "" : StrUtil.DOT + type);

        String md5 = SecureUtil.md5(file.getInputStream());
        UploadConfig activeConfig = fileStorageFactory.getDefaultConfig();

        // 重复文件检测
        String url;
        Files dbFiles = null;
        if (dedupEnabled) {
            dbFiles = getFileByMd5(md5, activeConfig.getId());
        }
        if (dbFiles != null) {
            url = dbFiles.getUrl();
        } else {
            // 通过策略模式上传
            url = fileStorageFactory.getStrategy(activeConfig).upload(file, fileUUID, userId);
        }

        // 存储数据库
        saveFileRecord(originalFilename, type, size, url, md5, activeConfig);

        redisUtils.delete(Constants.FILES_KEY);
        return url;
    }

    /**
     * 获取直传凭证（OSS/COS/MinIO 等支持前端直传的策略）
     * 前端拿到凭证后直接上传到云存储，不经过服务器
     */
    @LoginRequired
    @Operation(summary = "获取文件上传凭证")
    @GetMapping("/upload-policy")
    public Result getUploadPolicy(@RequestParam(defaultValue = "0", required = false) long fileSize) {
        Long userId = requireUserId();
        if (fileSize < 0) {
            return Result.error(Constants.CODE_400, "文件大小不能为负数");
        }
        FileStorageStrategy strategy = fileStorageFactory.getDefaultStrategy();
        if (!strategy.supportsDirectUpload()) {
            return Result.success(Map.of("uploadMode", "server"));
        }
        String fileUUID = IdUtil.fastSimpleUUID();
        Map<String, String> policy;
        try {
            policy = strategy.generateUploadPolicy(fileUUID, userId);
        } catch (RuntimeException e) {
            log.error("生成上传凭证失败: storage={}, tenantId={}", strategy.getType(), currentTenantId(), e);
            return Result.error(Constants.CODE_500,
                    "生成上传凭证失败：" + (e.getMessage() == null ? "请检查存储配置" : e.getMessage()));
        }
        if (policy == null || policy.isEmpty()) {
            return Result.error(Constants.CODE_500, "生成上传凭证失败：存储服务未返回凭证");
        }
        // 把 fileURL 也返回给前端，前端上传成功后需要用它来记录
        String fileUrl = strategy.buildFileUrl(fileUUID, userId);
        policy.put("fileUrl", fileUrl);
        policy.put("fileUUID", fileUUID);
        return Result.success(policy);
    }

    /**
     * 记录直传文件（前端直传云存储成功后调用，将URL记录到数据库）
     */
    @OperationLog(title = "文件管理", businessType = "INSERT")
    @LoginRequired
    @Operation(summary = "登记直传文件")
    @PostMapping("/record")
    public Result recordFile(@RequestBody Map<String, Object> params) {
        requireUserId();
        String fileUrl = (String) params.get("url");
        String fileName = safeFileName((String) params.get("name"));
        String fileType = params.get("type") == null ? "" : String.valueOf(params.get("type"));
        Object sizeObj = params.get("size");
        long size = sizeObj instanceof Number ? ((Number) sizeObj).longValue() : 0L;

        if (fileUrl == null || fileUrl.isEmpty()) {
            return Result.error(Constants.CODE_700, "文件URL不能为空");
        }
        if (size <= 0) {
            return Result.error(Constants.CODE_400, "文件大小必须大于0，单位为字节");
        }

        saveFileRecord(fileName, fileType, size, fileUrl, null, fileStorageFactory.getDefaultConfig());
        redisUtils.delete(Constants.FILES_KEY);
        return Result.success(fileUrl);
    }

    /**
     * 保存文件记录到数据库
     */
    private void saveFileRecord(String name, String type, long size, String url, String md5, UploadConfig activeConfig) {
        Files saveFile = new Files();
        saveFile.setName(name);
        saveFile.setType(type);
        saveFile.setSize(toKilobytes(size));
        saveFile.setUrl(url);
        saveFile.setMd5(md5);
        if (activeConfig.getId() != null) {
            saveFile.setStorageConfigId(activeConfig.getId());
        }
        saveFile.setTenantId(currentTenantId());
        fileMapper.insert(saveFile);
    }

    /**
     * 本地文件下载接口。
     * @param fileUUID 文件唯一标识
     * @param response HTTP 响应对象
     * @throws IOException 文件读取异常
     */
    @Operation(summary = "下载文件")
    @GetMapping("/download/{fileUUID:.+}")
    public void download(@PathVariable String fileUUID, HttpServletResponse response) throws IOException {
        // 安全校验：防止路径穿越攻击
        if (fileUUID.contains("..") || fileUUID.contains("\\") || fileUUID.contains("/")) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }
        // 优先使用默认本地存储配置的目录，避免服务工作目录变化导致上传与下载目录不一致
        File baseDir = resolveUploadRoot();
        // 根据文件的唯一标识码获取文件
        File uploadFile = new File(baseDir, fileUUID);
        if (!uploadFile.exists()) {
            // 兼容历史版本按用户目录保存的文件
            File[] userDirs = baseDir.listFiles(File::isDirectory);
            if (userDirs != null) {
                for (File userDir : userDirs) {
                    File candidate = new File(userDir, fileUUID);
                    if (candidate.exists()) {
                        uploadFile = candidate;
                        break;
                    }
                }
            }
        }
        // 校验文件是否在允许的目录内
        if (!uploadFile.getCanonicalFile().toPath().startsWith(baseDir.getCanonicalFile().toPath())) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            return;
        }
        if (!uploadFile.isFile()) {
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        String contentType = java.net.URLConnection.guessContentTypeFromName(fileUUID);
        boolean inline = contentType != null && INLINE_TYPES.contains(contentType);
        response.setContentType(inline ? contentType : "application/octet-stream");
        response.setHeader("X-Content-Type-Options", "nosniff");
        response.setHeader("Content-Disposition", (inline ? "inline" : "attachment") + ";filename=" + URLEncoder.encode(fileUUID, "UTF-8"));
        try (ServletOutputStream out = response.getOutputStream()) {
            java.nio.file.Files.copy(uploadFile.toPath(), out);
        }
    }


    private File resolveUploadRoot() {
        return fileStorageFactory.resolveLocalRoot(fileStorageFactory.getDefaultConfig()).toFile();
    }

    /**
     * 通过文件的md5查询文件
     * @param md5 文件摘要
     * @return 文件记录
     */
    private Files getFileByMd5(String md5, Long storageConfigId) {
        // 查询文件的md5是否存在
        LambdaQueryWrapper<Files> queryWrapper = new LambdaQueryWrapper<Files>()
                .eq(Files::getMd5, md5)
                .eq(Files::getIsDelete, false);
        if (storageConfigId == null) {
            queryWrapper.isNull(Files::getStorageConfigId);
        } else {
            queryWrapper.eq(Files::getStorageConfigId, storageConfigId);
        }
        List<Files> filesList = fileMapper.selectList(queryWrapper);
        return filesList.size() == 0 ? null : filesList.get(0);
    }

    /**
     * 历史路径兼容：GET /file/{fileUUID}（旧数据中头像等地址仍在使用该形式），
     * 转发到标准下载逻辑，避免历史引用 404/403。
     */
    @Operation(summary = "下载文件（兼容入口）")
    @GetMapping("/{fileUUID:.+}")
    public void downloadLegacy(@PathVariable String fileUUID, HttpServletResponse response) throws IOException {
        download(fileUUID, response);
    }

    @OperationLog(title = "文件管理", businessType = "UPDATE")
    @LoginRequired
    @Operation(summary = "修改文件信息")
    @PostMapping("/update")
    public Result update(@RequestBody FileUpdateDTO request) {
        if (request == null || request.getId() == null) {
            return Result.error(Constants.CODE_400, "文件ID不能为空");
        }
        if (!canManage(selectActive(request.getId()))) {
            return Result.error(Constants.CODE_404, "文件不存在或无权操作");
        }
        Files files = BeanConvert.to(FileUpdateDTO.class, Files.class, request);
        fileMapper.update(null, new LambdaUpdateWrapper<Files>()
                .eq(Files::getId, files.getId())
                .set(Files::getEnable, files.getEnable()));
        redisUtils.delete(Constants.FILES_KEY);
        return Result.success();
    }

    @LoginRequired
    @Operation(summary = "查询文件详情")
    @GetMapping("/detail/{id}")
    public Result getById(@PathVariable Integer id) {
        Files file = selectActive(id);
        if (!canManage(file)) {
            return Result.error(Constants.CODE_404, "文件不存在或无权访问");
        }
        return Result.success(file);
    }

    @OperationLog(title = "文件管理", businessType = "DELETE")
    @Operation(summary = "删除文件")
    @DeleteMapping("/{id}")
    public Result delete(@PathVariable Integer id) {
        Files files = selectActive(id);
        if (!canManage(files)) {
            return Result.error(Constants.CODE_404, "文件不存在或无权操作");
        }
        deletePhysicalFile(files);
        fileMapper.update(null, new LambdaUpdateWrapper<Files>()
                .eq(Files::getId, id)
                .set(Files::getIsDelete, true));
        redisUtils.delete(Constants.FILES_KEY);
        return Result.success();
    }

    @OperationLog(title = "文件管理", businessType = "DELETE")
    @Operation(summary = "批量删除文件")
    @PostMapping("/del/batch")
    public Result deleteBatch(@RequestBody List<Integer> ids) {
        if (ids == null || ids.isEmpty()) {
            return Result.success();
        }
        LambdaQueryWrapper<Files> queryWrapper = new LambdaQueryWrapper<Files>()
                .in(Files::getId, ids)
                .eq(Files::getIsDelete, false);
        // 非管理员只能删除自己上传的文件
        if (!isAdminUser()) {
            Long currentUserId = SecurityUtils.getUserId();
            if (currentUserId == null) {
                return Result.error(Constants.CODE_401, "登录已过期，请重新登录");
            }
            queryWrapper.eq(Files::getCreateBy, currentUserId);
        }
        List<Files> files = fileMapper.selectList(queryWrapper);
        if (files.isEmpty()) {
            return Result.error(Constants.CODE_403, "没有可删除的文件（无权操作他人文件）");
        }
        List<Integer> selectedIds = files.stream().map(Files::getId).toList();
        for (Files file : files) {
            deletePhysicalFile(file, selectedIds);
        }
        fileMapper.update(null, new LambdaUpdateWrapper<Files>()
                .in(Files::getId, files.stream().map(Files::getId).toList())
                .set(Files::getIsDelete, true));
        redisUtils.delete(Constants.FILES_KEY);
        return Result.success();
    }

    /**
     * 根据存储策略删除物理文件
     */
    /** 查询未逻辑删除的文件记录（sys_file 删除标记字段为 is_delete） */
    private Files selectActive(Integer id) {
        if (id == null) {
            return null;
        }
        return fileMapper.selectOne(new LambdaQueryWrapper<Files>()
                .eq(Files::getId, id)
                .eq(Files::getIsDelete, false));
    }

    /** 当前登录用户是否为平台管理员（管理员可管理全量文件） */
    private boolean isAdminUser() {
        LoginUser user = SecurityUtils.getCheckUser();
        if (user == null) {
            return false;
        }
        if ("ROLE_ADMIN".equals(user.getRole())) {
            return true;
        }
        java.util.List<String> flags = user.getRoleFlags();
        return flags != null && flags.contains("ROLE_ADMIN");
    }

    /** 文件是否归属当前用户（管理员视为全部可见） */
    private boolean canManage(Files file) {
        if (file == null) {
            return false;
        }
        if (isAdminUser()) {
            return true;
        }
        Long userId = SecurityUtils.getUserId();
        return userId != null && userId.equals(file.getCreateBy());
    }
    private void deletePhysicalFile(Files file) {
        if (file == null) return;
        deletePhysicalFile(file, List.of(file.getId()));
    }

    private void deletePhysicalFile(Files file, List<Integer> deletingIds) {
        if (file == null || file.getUrl() == null || file.getUrl().isEmpty()) return;
        if (fileMapper.selectCount(new LambdaQueryWrapper<Files>()
                .eq(Files::getUrl, file.getUrl())
                .eq(Files::getIsDelete, false)
                .notIn(Files::getId, deletingIds)) > 0) {
            return;
        }
        fileStorageFactory.deleteBatch(file.getStorageConfigId(), List.of(file.getUrl()));
    }

    /**
     * 分页查询接口
     * @param pageNum 页码
     * @param pageSize 每页条数
     * @param name 文件名称
     * @return 分页文件记录
     */
    @Operation(summary = "分页查询文件")
    @GetMapping("/page")
    public Result findPage(@RequestParam Integer pageNum,
                           @RequestParam Integer pageSize,
                           @RequestParam(defaultValue = "") String name) {

        int safePageNum = pageNum == null ? 1 : Math.max(pageNum, 1);
        int safePageSize = pageSize == null ? 20 : Math.min(Math.max(pageSize, 1), 100);

        // 查询未删除的记录
        LambdaQueryWrapperX<Files> queryWrapper = new LambdaQueryWrapperX<Files>()
                .eq(Files::getIsDelete, false)
                .likeIfPresent(Files::getName, name)
                .orderByDesc(Files::getId);
        // 非管理员只能看到自己上传的文件，避免跨用户/跨租户越权查看
        if (!isAdminUser()) {
            Long currentUserId = SecurityUtils.getUserId();
            if (currentUserId == null) {
                return Result.error(Constants.CODE_401, "登录已过期，请重新登录");
            }
            queryWrapper.eq(Files::getCreateBy, currentUserId);
        }
        Page<Files> page = fileMapper.selectPage(new Page<>(safePageNum, safePageSize), queryWrapper);
        Page<FilePageDTO> dtoPage = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        dtoPage.setRecords(page.getRecords().stream().map(this::toFilePageDTO).toList());
        return Result.success(dtoPage);
    }

    /**
     * 查询文件引用列表
     */
    private FilePageDTO toFilePageDTO(Files file) {
        FilePageDTO dto = BeanUtil.copyProperties(file, FilePageDTO.class);
        dto.setFileName(file.getName());
        dto.setFileType(file.getType());
        dto.setFileSize(file.getSize());
        return dto;
    }

    @LoginRequired
    @Operation(summary = "查询文件引用")
    @GetMapping("/{id}/references")
    public Result getReferences(@PathVariable Integer id) {
        if (!canManage(selectActive(id))) {
            return Result.error(Constants.CODE_404, "文件不存在或无权访问");
        }
        return Result.success(fileReferenceService.getFileReferences(id));
    }

    /**
     * 手动触发文件垃圾回收
     */
    @OperationLog(title = "文件管理", businessType = "OTHER")
    @Operation(summary = "清理无引用文件")
    @PostMapping("/gc")
    public Result triggerGc() {
        int count = fileReferenceService.cleanupOrphanFiles();
        return Result.success("清理了 " + count + " 个无引用文件");
    }

    private Long requireUserId() {
        Long userId = SecurityUtils.getUserId();
        if (userId == null || userId <= 0) {
            throw new com.eighteenChen.framework.common.exception.ServiceException(
                    Constants.CODE_401, "用户未登录");
        }
        return userId;
    }

    private Long currentTenantId() {
        return tenantProperties.isEnabled() ? TenantUtils.requireTenantId() : null;
    }

    private String safeFileName(String originalFilename) {
        if (originalFilename == null || originalFilename.isBlank()) {
            return "upload";
        }
        String normalized = originalFilename.replace('\\', '/');
        int separator = normalized.lastIndexOf('/');
        normalized = separator >= 0 ? normalized.substring(separator + 1) : normalized;
        return normalized.isBlank() ? "upload" : normalized;
    }

    private long toKilobytes(long bytes) {
        return bytes <= 0 ? 0L : (bytes - 1L) / 1024L + 1L;
    }


}
