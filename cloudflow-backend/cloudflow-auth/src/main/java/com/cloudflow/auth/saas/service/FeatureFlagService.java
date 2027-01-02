package com.cloudflow.auth.saas.service;

import com.cloudflow.auth.saas.domain.SysFeatureFlag;
import com.cloudflow.auth.saas.domain.SysFeatureFlagOverride;
import com.cloudflow.auth.saas.mapper.SysFeatureFlagMapper;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.feature.FeatureFlagEvaluator;
import com.cloudflow.common.core.feature.FeatureFlagSnapshot;
import com.cloudflow.common.redis.feature.RedisFeatureFlagReader;
import com.cloudflow.common.tenant.TenantBroker;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 平台级功能灰度开关（Feature Flags）管理与 Redis 广播服务。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FeatureFlagService {

    private final SysFeatureFlagMapper featureFlagMapper;
    private final RedisFeatureFlagReader flagReader;
    private final ObjectMapper objectMapper;

    public record FeatureFlagOverrideVO(
            Long id,
            String flagKey,
            Long targetTenantId,
            String overrideMode,
            String remark,
            LocalDateTime updateTime) implements Serializable {
    }

    public record FeatureFlagVO(
            Long flagId,
            String flagKey,
            String flagName,
            String module,
            String description,
            boolean defaultEnabled,
            int rolloutPct,
            List<String> enabledPackages,
            String status,
            Integer version,
            List<FeatureFlagOverrideVO> overrides,
            LocalDateTime updateTime) implements Serializable {
    }

    public record FeatureFlagSaveRequest(
            String flagKey,
            String flagName,
            String module,
            String description,
            Boolean defaultEnabled,
            Integer rolloutPct,
            List<String> enabledPackages,
            String status) implements Serializable {
    }

    public record FeatureFlagOverrideRequest(
            String overrideMode,
            String remark) implements Serializable {
    }

    public record TenantFeatureEvalVO(
            Long tenantId,
            List<String> enabledFlags,
            Map<String, Boolean> evaluations) implements Serializable {
    }

    @EventListener(ApplicationReadyEvent.class)
    public void publishSnapshotOnStartup() {
        try {
            refreshAndBroadcastSnapshot();
        } catch (Exception e) {
            log.warn("启动期同步功能灰度开关快照跳过（可能尚未执行迁移）: {}", e.getMessage());
        }
    }

    public List<FeatureFlagVO> listAllFlags() {
        return TenantBroker.applyWithoutTenant(ignored -> {
            List<SysFeatureFlag> flags = featureFlagMapper.selectAllActiveFlags();
            List<SysFeatureFlagOverride> allOverrides = featureFlagMapper.selectAllActiveOverrides();
            Map<String, List<FeatureFlagOverrideVO>> grouped = new LinkedHashMap<>();
            if (allOverrides != null) {
                for (SysFeatureFlagOverride ov : allOverrides) {
                    grouped.computeIfAbsent(ov.getFlagKey(), k -> new ArrayList<>())
                            .add(new FeatureFlagOverrideVO(
                                    ov.getId(), ov.getFlagKey(), ov.getTargetTenantId(),
                                    ov.getOverrideMode(), ov.getRemark(), ov.getUpdateTime()));
                }
            }
            List<FeatureFlagVO> result = new ArrayList<>();
            if (flags != null) {
                for (SysFeatureFlag f : flags) {
                    result.add(toVO(f, grouped.getOrDefault(f.getFlagKey(), List.of())));
                }
            }
            return result;
        });
    }

    @Audit(name = "保存功能灰度开关", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public FeatureFlagVO saveFlag(FeatureFlagSaveRequest req) {
        if (req == null || !StringUtils.hasText(req.flagKey()) || !StringUtils.hasText(req.flagName())) {
            throw new ServiceException("开关标识与名称不能为空", 400);
        }
        String key = req.flagKey().trim().toLowerCase(Locale.ROOT);
        if (!key.matches("[a-z0-9._-]{2,64}")) {
            throw new ServiceException("开关标识仅支持小写字母、数字、点、下划线和连字符（2-64位）", 400);
        }
        int rollout = req.rolloutPct() == null ? 0 : Math.max(0, Math.min(100, req.rolloutPct()));
        String module = StringUtils.hasText(req.module()) ? req.module().trim().toUpperCase(Locale.ROOT) : "SYSTEM";
        String status = StringUtils.hasText(req.status()) ? req.status().trim().toUpperCase(Locale.ROOT) : "ACTIVE";
        if (!Set.of("ACTIVE", "ARCHIVED").contains(status)) {
            throw new ServiceException("开关状态仅支持 ACTIVE 或 ARCHIVED", 400);
        }
        String pkgJson = encodePackages(req.enabledPackages());
        String actor = currentActor();
        LocalDateTime now = LocalDateTime.now();

        FeatureFlagVO saved = TenantBroker.applyWithoutTenant(ignored -> {
            SysFeatureFlag existing = featureFlagMapper.selectByFlagKey(key);
            if (existing == null) {
                SysFeatureFlag entity = new SysFeatureFlag();
                entity.setFlagKey(key);
                entity.setFlagName(req.flagName().trim());
                entity.setModule(module);
                entity.setDescription(req.description());
                entity.setDefaultEnabled(Boolean.TRUE.equals(req.defaultEnabled()) ? 1 : 0);
                entity.setRolloutPct(rollout);
                entity.setEnabledPackagesJson(pkgJson);
                entity.setStatus(status);
                entity.setDeleted(0);
                entity.setVersion(0);
                entity.setCreateBy(actor);
                entity.setUpdateBy(actor);
                entity.setCreateTime(now);
                entity.setUpdateTime(now);
                featureFlagMapper.insert(entity);
                return toVO(entity, List.of());
            } else {
                existing.setFlagName(req.flagName().trim());
                existing.setModule(module);
                existing.setDescription(req.description());
                existing.setDefaultEnabled(Boolean.TRUE.equals(req.defaultEnabled()) ? 1 : 0);
                existing.setRolloutPct(rollout);
                existing.setEnabledPackagesJson(pkgJson);
                existing.setStatus(status);
                existing.setUpdateBy(actor);
                existing.setUpdateTime(now);
                featureFlagMapper.updateById(existing);
                List<SysFeatureFlagOverride> ovs = featureFlagMapper.selectOverridesByFlagKey(key);
                List<FeatureFlagOverrideVO> ovVos = ovs == null ? List.of() : ovs.stream()
                        .map(ov -> new FeatureFlagOverrideVO(
                                ov.getId(), ov.getFlagKey(), ov.getTargetTenantId(),
                                ov.getOverrideMode(), ov.getRemark(), ov.getUpdateTime()))
                        .toList();
                return toVO(existing, ovVos);
            }
        });
        refreshAndBroadcastSnapshot();
        return saved;
    }

    @Audit(name = "设置租户功能灰度覆写", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void setTenantOverride(String flagKey, Long targetTenantId, FeatureFlagOverrideRequest req) {
        if (!StringUtils.hasText(flagKey) || targetTenantId == null || targetTenantId <= 0 || req == null) {
            throw new ServiceException("灰度覆写参数不完整", 400);
        }
        String mode = req.overrideMode() == null ? "" : req.overrideMode().trim().toUpperCase(Locale.ROOT);
        if (!Set.of(FeatureFlagEvaluator.OVERRIDE_ALLOW, FeatureFlagEvaluator.OVERRIDE_DENY).contains(mode)) {
            throw new ServiceException("覆写模式仅支持 ALLOW 或 DENY", 400);
        }
        String key = flagKey.trim().toLowerCase(Locale.ROOT);
        TenantBroker.runWithoutTenant(() -> {
            SysFeatureFlag existing = featureFlagMapper.selectByFlagKey(key);
            if (existing == null) {
                throw new ServiceException("灰度开关不存在: " + key, 404);
            }
            featureFlagMapper.upsertOverride(key, targetTenantId, mode, req.remark(), currentActor(), LocalDateTime.now());
        });
        refreshAndBroadcastSnapshot();
    }

    @Audit(name = "移除租户功能灰度覆写", highRisk = true)
    @Transactional(rollbackFor = Exception.class)
    public void removeTenantOverride(String flagKey, Long targetTenantId) {
        if (!StringUtils.hasText(flagKey) || targetTenantId == null || targetTenantId <= 0) {
            throw new ServiceException("灰度覆写参数不完整", 400);
        }
        String key = flagKey.trim().toLowerCase(Locale.ROOT);
        TenantBroker.runWithoutTenant(() ->
                featureFlagMapper.removeOverride(key, targetTenantId, currentActor(), LocalDateTime.now()));
        refreshAndBroadcastSnapshot();
    }

    public TenantFeatureEvalVO evaluateForTenant(Long tenantId) {
        FeatureFlagSnapshot snapshot = buildSnapshotFromDb();
        Map<String, Boolean> evaluations = new LinkedHashMap<>();
        List<String> enabled = new ArrayList<>();
        if (snapshot.flags() != null) {
            for (String key : snapshot.flags().keySet()) {
                boolean ok = FeatureFlagEvaluator.evaluateFromSnapshot(snapshot, key, tenantId);
                evaluations.put(key, ok);
                if (ok) {
                    enabled.add(key);
                }
            }
        }
        Collections.sort(enabled);
        return new TenantFeatureEvalVO(tenantId, enabled, evaluations);
    }

    public List<String> listEnabledFlagsForTenant(Long tenantId) {
        List<String> cached = flagReader.listEnabledFlags(tenantId);
        if (cached != null && !cached.isEmpty()) {
            return cached;
        }
        try {
            FeatureFlagSnapshot snapshot = refreshAndBroadcastSnapshot();
            List<String> enabled = new ArrayList<>();
            if (snapshot.flags() != null) {
                for (String key : snapshot.flags().keySet()) {
                    if (FeatureFlagEvaluator.evaluateFromSnapshot(snapshot, key, tenantId)) {
                        enabled.add(key);
                    }
                }
            }
            Collections.sort(enabled);
            return enabled;
        } catch (Exception e) {
            log.debug("计算租户灰度开关列表降级返回空集合: tenantId={}, err={}", tenantId, e.getMessage());
            return Collections.emptyList();
        }
    }

    public FeatureFlagSnapshot refreshAndBroadcastSnapshot() {
        FeatureFlagSnapshot snapshot = buildSnapshotFromDb();
        flagReader.publishSnapshot(snapshot);
        return snapshot;
    }

    public FeatureFlagSnapshot buildSnapshotFromDb() {
        return TenantBroker.applyWithoutTenant(ignored -> {
            List<SysFeatureFlag> flags = featureFlagMapper.selectAllActiveFlags();
            List<SysFeatureFlagOverride> overrides = featureFlagMapper.selectAllActiveOverrides();
            List<SysFeatureFlagMapper.TenantPackageBindingRow> bindings = featureFlagMapper.selectTenantPackageBindings();

            Map<String, FeatureFlagSnapshot.FlagRule> ruleMap = new LinkedHashMap<>();
            if (flags != null) {
                for (SysFeatureFlag f : flags) {
                    ruleMap.put(f.getFlagKey(), new FeatureFlagSnapshot.FlagRule(
                            f.getFlagKey(),
                            Integer.valueOf(1).equals(f.getDefaultEnabled()),
                            f.getRolloutPct() == null ? 0 : f.getRolloutPct(),
                            decodePackages(f.getEnabledPackagesJson()),
                            f.getStatus()));
                }
            }
            Map<Long, String> pkgMap = new LinkedHashMap<>();
            if (bindings != null) {
                for (SysFeatureFlagMapper.TenantPackageBindingRow row : bindings) {
                    if (row.tenantId() != null && StringUtils.hasText(row.packageCode())) {
                        pkgMap.put(row.tenantId(), row.packageCode());
                    }
                }
            }
            Map<String, Map<Long, String>> ovMap = new LinkedHashMap<>();
            if (overrides != null) {
                for (SysFeatureFlagOverride ov : overrides) {
                    ovMap.computeIfAbsent(ov.getFlagKey(), k -> new LinkedHashMap<>())
                            .put(ov.getTargetTenantId(), ov.getOverrideMode());
                }
            }
            return new FeatureFlagSnapshot(System.currentTimeMillis(), ruleMap, pkgMap, ovMap);
        });
    }

    private FeatureFlagVO toVO(SysFeatureFlag f, List<FeatureFlagOverrideVO> overrides) {
        return new FeatureFlagVO(
                f.getFlagId(),
                f.getFlagKey(),
                f.getFlagName(),
                f.getModule(),
                f.getDescription(),
                Integer.valueOf(1).equals(f.getDefaultEnabled()),
                f.getRolloutPct() == null ? 0 : f.getRolloutPct(),
                decodePackages(f.getEnabledPackagesJson()),
                f.getStatus(),
                f.getVersion(),
                overrides,
                f.getUpdateTime());
    }

    private List<String> decodePackages(String json) {
        if (!StringUtils.hasText(json)) {
            return List.of();
        }
        try {
            List<String> parsed = objectMapper.readValue(json, new TypeReference<List<String>>() { });
            return parsed == null ? List.of() : parsed;
        } catch (Exception e) {
            return List.of();
        }
    }

    private String encodePackages(List<String> packages) {
        if (packages == null || packages.isEmpty()) {
            return "[]";
        }
        List<String> cleaned = new ArrayList<>();
        for (String p : packages) {
            if (StringUtils.hasText(p)) {
                cleaned.add(p.trim().toUpperCase(Locale.ROOT));
            }
        }
        try {
            return objectMapper.writeValueAsString(cleaned);
        } catch (Exception e) {
            return "[]";
        }
    }

    private String currentActor() {
        String name = UserContext.getUserName();
        return StringUtils.hasText(name) ? name : "system";
    }
}
