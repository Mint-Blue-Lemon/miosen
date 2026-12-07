package com.eighteenChen.framework.web.service;

import com.eighteenChen.ManagementEntity.ApiSyncState;
import org.semver4j.Semver;

import java.util.Objects;

/** 发布批次优先；未配置批次的开发模式只比较合法语义版本，不排序提交哈希。 */
final class ApiReleasePolicy {
    private ApiReleasePolicy() {}

    static String rejection(long generation, String release, ApiSyncState accepted) {
        if (generation < 0) return "部署批次不能小于零";
        if (accepted == null || accepted.getReleaseId() == null) return null;
        long previous = accepted.getGeneration() == null ? 0 : accepted.getGeneration();
        if (generation < previous) return "旧部署批次不能覆盖已接受的接口目录";
        if (generation > 0 && generation == previous && !Objects.equals(release, accepted.getReleaseId()))
            return "同一部署批次不能使用不同发布标识";
        if (generation > previous || generation > 0) return null;
        Semver current = Semver.parse(stripPrefix(release));
        Semver latest = Semver.parse(stripPrefix(accepted.getReleaseId()));
        if (current != null && latest != null && current.isLowerThan(latest)) return "旧语义版本不能覆盖已接受的接口目录；回滚请使用更高部署批次";
        if (!Objects.equals(release, accepted.getReleaseId()) && (current == null || latest == null))
            return "不同的非语义发布标识不能比较新旧，请配置部署批次";
        return null;
    }

    private static String stripPrefix(String value) { return value != null && value.startsWith("v") ? value.substring(1) : value; }
}
