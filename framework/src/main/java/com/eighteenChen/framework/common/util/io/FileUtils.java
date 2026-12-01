package com.eighteenChen.framework.common.util.io;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Base64;

/**
 * 文件工具类
 */
public class FileUtils {

    /** 获取文件扩展名（不含点号） */
    public static String getExtension(String filename) {
        if (filename == null) return "";
        int dotIndex = filename.lastIndexOf('.');
        if (dotIndex < 0 || dotIndex == filename.length() - 1) return "";
        return filename.substring(dotIndex + 1).toLowerCase();
    }

    /** 获取文件名（不含路径） */
    public static String getName(String path) {
        if (path == null) return null;
        int lastSep = Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
        return lastSep < 0 ? path : path.substring(lastSep + 1);
    }

    /** 获取文件名（不含扩展名） */
    public static String getNameWithoutExtension(String filename) {
        String name = getName(filename);
        if (name == null) return null;
        int dotIndex = name.lastIndexOf('.');
        return dotIndex < 0 ? name : name.substring(0, dotIndex);
    }

    /** 判断文件是否是图片 */
    public static boolean isImage(String filename) {
        String ext = getExtension(filename);
        return "jpg".equals(ext) || "jpeg".equals(ext) || "png".equals(ext)
                || "gif".equals(ext) || "bmp".equals(ext) || "webp".equals(ext)
                || "svg".equals(ext);
    }

    /** 判断文件是否是视频 */
    public static boolean isVideo(String filename) {
        String ext = getExtension(filename);
        return "mp4".equals(ext) || "avi".equals(ext) || "mov".equals(ext)
                || "wmv".equals(ext) || "flv".equals(ext) || "mkv".equals(ext);
    }

    /** 判断文件是否是文档 */
    public static boolean isDocument(String filename) {
        String ext = getExtension(filename);
        return "doc".equals(ext) || "docx".equals(ext) || "pdf".equals(ext)
                || "xls".equals(ext) || "xlsx".equals(ext) || "ppt".equals(ext)
                || "pptx".equals(ext) || "txt".equals(ext);
    }

    /** 格式化文件大小（如 "1.5 MB"） */
    public static String formatSize(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format("%.1f KB", bytes / 1024.0);
        if (bytes < 1024 * 1024 * 1024) return String.format("%.1f MB", bytes / (1024.0 * 1024));
        return String.format("%.1f GB", bytes / (1024.0 * 1024 * 1024));
    }

    /** 读取文件内容为字符串 */
    public static String readAsString(String path) throws IOException {
        return Files.readString(Path.of(path), StandardCharsets.UTF_8);
    }

    /** 读取文件内容为字节数组 */
    public static byte[] readAsBytes(String path) throws IOException {
        return Files.readAllBytes(Path.of(path));
    }

    /** 写入字符串到文件 */
    public static void writeString(String path, String content) throws IOException {
        Files.writeString(Path.of(path), content, StandardCharsets.UTF_8);
    }

    /** 写入字节数组到文件 */
    public static void writeBytes(String path, byte[] bytes) throws IOException {
        Files.write(Path.of(path), bytes);
    }

    /** 复制文件 */
    public static void copy(String source, String target) throws IOException {
        Files.copy(Path.of(source), Path.of(target), StandardCopyOption.REPLACE_EXISTING);
    }

    /** 移动/重命名文件 */
    public static void move(String source, String target) throws IOException {
        Files.move(Path.of(source), Path.of(target), StandardCopyOption.REPLACE_EXISTING);
    }

    /** 删除文件 */
    public static boolean delete(String path) {
        try {
            return Files.deleteIfExists(Path.of(path));
        } catch (IOException e) {
            return false;
        }
    }

    /** 创建目录（含父目录） */
    public static void mkdirs(String path) throws IOException {
        Files.createDirectories(Path.of(path));
    }

    /** 判断文件是否存在 */
    public static boolean exists(String path) {
        return Files.exists(Path.of(path));
    }

    /** 获取文件大小 */
    public static long size(String path) throws IOException {
        return Files.size(Path.of(path));
    }

    /** 文件转 Base64 */
    public static String toBase64(String path) throws IOException {
        byte[] bytes = readAsBytes(path);
        return Base64.getEncoder().encodeToString(bytes);
    }

    /** Base64 转文件 */
    public static void fromBase64(String base64, String targetPath) throws IOException {
        byte[] bytes = Base64.getDecoder().decode(base64);
        writeBytes(targetPath, bytes);
    }

    /** 安全创建临时文件 */
    public static File createTempFile(String prefix, String suffix) throws IOException {
        return File.createTempFile(prefix, suffix);
    }
}
