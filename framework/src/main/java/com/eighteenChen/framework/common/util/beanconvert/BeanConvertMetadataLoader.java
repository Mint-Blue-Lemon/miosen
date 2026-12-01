package com.eighteenChen.framework.common.util.beanconvert;

import com.eighteenChen.framework.common.exception.BeanConvertException;
import com.eighteenChen.framework.common.util.BeanConvert;
import com.eighteenChen.framework.common.util.spring.SpringUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

@Component
@Slf4j
public class BeanConvertMetadataLoader implements SmartInitializingSingleton {

    private static final String METADATA_PATH = "META-INF/bean-convert-pairs.txt";

    @Override
    public void afterSingletonsInstantiated() {
        try {
            Resource[] resources = new PathMatchingResourcePatternResolver()
                    .getResources("classpath*:" + METADATA_PATH);
            if (resources.length > 0) {
                validateResources(resources);
                return;
            }
        } catch (Exception e) {
            throw new BeanConvertException("BeanConvert 元数据聚合读取失败: " + e.getMessage());
        }

        if (SpringUtils.isProd()) {
            throw new BeanConvertException("生产环境缺少 BeanConvert 元数据文件: " + METADATA_PATH);
        }
        String sourceRoot = new java.io.File("").getAbsolutePath();
        log.warn("BeanConvert 元数据文件不存在: {}，开发环境回退到源码扫描模式，起始目录: {}", METADATA_PATH, sourceRoot);
        try {
            java.nio.file.Path temp = java.nio.file.Files.createTempFile("bean-convert-pairs", ".txt");
            BeanConvertMetadataGenerator.main(new String[]{sourceRoot, temp.toString()});
            validateFile(temp);
            java.nio.file.Files.deleteIfExists(temp);
        } catch (Exception e) {
            throw new BeanConvertException("BeanConvert 开发环境回退源码扫描校验失败: " + e.getMessage());
        }
    }

    private void validateResources(Resource[] resources) throws Exception {
        int total = 0;
        log.info("BeanConvert 发现 {} 个元数据资源", resources.length);
        for (Resource resource : resources) {
            int count;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
                count = validateReader(reader);
            }
            log.info("BeanConvert 元数据资源: {} -> {} 组转换对", safeDescription(resource), count);
            total += count;
        }
        log.info("BeanConvert 启动校验完成，共通过 {} 组转换对", total);
    }

    private void validateResource(ClassPathResource resource) throws Exception {
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8))) {
            validateReader(reader);
        }
    }

    private void validateFile(java.nio.file.Path file) throws Exception {
        try (BufferedReader reader = java.nio.file.Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            int total = validateReader(reader);
            log.info("BeanConvert 启动校验完成，共通过 {} 组转换对", total);
        }
    }

    private int validateReader(BufferedReader reader) throws Exception {
        int success = 0;
        String line;
        while ((line = reader.readLine()) != null) {
            if (line.isBlank()) {
                continue;
            }
            String[] parts = line.split("\\|", -1);
            if (parts.length < 2) {
                continue;
            }
            Class<?> source = Class.forName(parts[0]);
            Class<?> target = Class.forName(parts[1]);
            Set<String> ignored = new LinkedHashSet<>();
            if (parts.length > 2 && !parts[2].isBlank()) {
                ignored.addAll(Arrays.asList(parts[2].split(",")));
            }
            BeanConvert.validate(source, target, ignored);
            success++;
        }
        return success;
    }

    private String safeDescription(Resource resource) {
        try {
            return resource.getURL().toString();
        } catch (Exception e) {
            return resource.getDescription();
        }
    }
}
