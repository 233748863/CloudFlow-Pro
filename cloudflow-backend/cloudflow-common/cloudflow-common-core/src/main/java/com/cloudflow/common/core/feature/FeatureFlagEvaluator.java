package com.cloudflow.common.core.feature;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/**
 * 四级确定性功能灰度开关求值引擎（优先级 1 &gt; 2 &gt; 3 &gt; 4）：
 * <ol>
 *   <li>租户显式覆写（DENY 强制关 / ALLOW 强制开）</li>
 *   <li>租户所属套餐编码在 enabledPackages 名单中</li>
 *   <li>稳定百分比灰度：CRC32(flagKey + ":" + tenantId) % 100 &lt; rolloutPct</li>
 *   <li>全局默认开关值 defaultEnabled</li>
 * </ol>
 */
public final class FeatureFlagEvaluator {

    public static final String OVERRIDE_ALLOW = "ALLOW";
    public static final String OVERRIDE_DENY = "DENY";

    private FeatureFlagEvaluator() {
    }

    public static boolean evaluate(
            FeatureFlagSnapshot.FlagRule rule,
            Long tenantId,
            String tenantPackageCode,
            String tenantOverrideMode) {
        if (rule == null) {
            return true;
        }
        if (rule.status() != null && !"ACTIVE".equalsIgnoreCase(rule.status())) {
            return false;
        }
        // Level 1: 租户显式覆写
        if (OVERRIDE_DENY.equalsIgnoreCase(tenantOverrideMode)) {
            return false;
        }
        if (OVERRIDE_ALLOW.equalsIgnoreCase(tenantOverrideMode)) {
            return true;
        }
        // Level 2: 套餐白名单
        List<String> pkgs = rule.enabledPackages();
        if (tenantPackageCode != null && !tenantPackageCode.isBlank() && pkgs != null && !pkgs.isEmpty()) {
            for (String code : pkgs) {
                if (tenantPackageCode.equalsIgnoreCase(code)) {
                    return true;
                }
            }
        }
        // Level 3: 确定性百分比灰度
        int pct = Math.max(0, Math.min(100, rule.rolloutPct()));
        if (pct > 0 && tenantId != null) {
            int bucket = stableBucket(rule.flagKey(), tenantId);
            if (bucket < pct) {
                return true;
            }
        }
        // Level 4: 全局默认
        return rule.defaultEnabled();
    }

    public static boolean evaluateFromSnapshot(FeatureFlagSnapshot snapshot, String flagKey, Long tenantId) {
        if (snapshot == null || flagKey == null || flagKey.isBlank()) {
            return true;
        }
        Map<String, FeatureFlagSnapshot.FlagRule> flags = snapshot.flags();
        if (flags == null) {
            return true;
        }
        FeatureFlagSnapshot.FlagRule rule = flags.get(flagKey);
        if (rule == null) {
            return true;
        }
        String pkgCode = (tenantId != null && snapshot.tenantPackages() != null)
                ? snapshot.tenantPackages().get(tenantId) : null;
        String overrideMode = null;
        if (tenantId != null && snapshot.overrides() != null) {
            Map<Long, String> perTenant = snapshot.overrides().get(flagKey);
            if (perTenant != null) {
                overrideMode = perTenant.get(tenantId);
            }
        }
        return evaluate(rule, tenantId, pkgCode, overrideMode);
    }

    public static int stableBucket(String flagKey, Long tenantId) {
        CRC32 crc32 = new CRC32();
        String input = (flagKey == null ? "" : flagKey) + ":" + (tenantId == null ? 0L : tenantId);
        crc32.update(input.getBytes(StandardCharsets.UTF_8));
        return (int) (crc32.getValue() % 100L);
    }
}
