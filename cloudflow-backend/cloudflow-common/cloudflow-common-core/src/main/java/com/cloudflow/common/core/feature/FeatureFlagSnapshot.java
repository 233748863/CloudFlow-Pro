package com.cloudflow.common.core.feature;

import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 存储在 Redis 中供所有微服务共享读取的功能灰度快照。
 */
public record FeatureFlagSnapshot(
        long versionEpochMillis,
        Map<String, FlagRule> flags,
        Map<Long, String> tenantPackages,
        Map<String, Map<Long, String>> overrides) implements Serializable {

    public record FlagRule(
            String flagKey,
            boolean defaultEnabled,
            int rolloutPct,
            List<String> enabledPackages,
            String status) implements Serializable {
    }
}
