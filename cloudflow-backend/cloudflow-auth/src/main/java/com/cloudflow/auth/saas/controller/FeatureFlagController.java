package com.cloudflow.auth.saas.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.platform.PlatformAccessService;
import com.cloudflow.auth.saas.service.FeatureFlagService;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 平台多租户功能灰度开关（Feature Flags）控制器。
 */
@RestController
@RequestMapping("/system/feature-flags")
@RequiredArgsConstructor
public class FeatureFlagController {

    private final FeatureFlagService featureFlagService;
    private final PlatformAccessService platformAccess;

    @GetMapping
    @SaCheckPermission("system:tenant:list")
    public R<List<FeatureFlagService.FeatureFlagVO>> list() {
        platformAccess.requireRecent("system:tenant:list");
        return R.ok(featureFlagService.listAllFlags());
    }

    @PostMapping
    @RepeatSubmit
    @SysLog("新增平台功能灰度开关")
    @SaCheckPermission("system:tenant:edit")
    public R<FeatureFlagService.FeatureFlagVO> create(@RequestBody FeatureFlagService.FeatureFlagSaveRequest request) {
        platformAccess.requireRecent("system:tenant:edit");
        return R.ok(featureFlagService.saveFlag(request));
    }

    @PutMapping
    @RepeatSubmit
    @SysLog("更新平台功能灰度开关")
    @SaCheckPermission("system:tenant:edit")
    public R<FeatureFlagService.FeatureFlagVO> update(@RequestBody FeatureFlagService.FeatureFlagSaveRequest request) {
        platformAccess.requireRecent("system:tenant:edit");
        return R.ok(featureFlagService.saveFlag(request));
    }

    @PutMapping("/{flagKey}/overrides/{targetTenantId}")
    @RepeatSubmit
    @SysLog("设置租户功能灰度覆写")
    @SaCheckPermission("system:tenant:edit")
    public R<Void> setOverride(
            @PathVariable("flagKey") String flagKey,
            @PathVariable("targetTenantId") Long targetTenantId,
            @RequestBody FeatureFlagService.FeatureFlagOverrideRequest request) {
        platformAccess.requireRecent("system:tenant:edit");
        featureFlagService.setTenantOverride(flagKey, targetTenantId, request);
        return R.ok();
    }

    @DeleteMapping("/{flagKey}/overrides/{targetTenantId}")
    @SysLog("移除租户功能灰度覆写")
    @SaCheckPermission("system:tenant:edit")
    public R<Void> removeOverride(
            @PathVariable("flagKey") String flagKey,
            @PathVariable("targetTenantId") Long targetTenantId) {
        platformAccess.requireRecent("system:tenant:edit");
        featureFlagService.removeTenantOverride(flagKey, targetTenantId);
        return R.ok();
    }

    @GetMapping("/evaluate")
    @SaCheckPermission("system:auth:info")
    public R<FeatureFlagService.TenantFeatureEvalVO> evaluate(
            @RequestParam(value = "tenantId", required = false) Long tenantId) {
        Long effectiveTenantId = tenantId;
        if (effectiveTenantId != null) {
            platformAccess.requireRecent("system:tenant:list");
        } else {
            effectiveTenantId = TenantContext.getTenantId();
            if (effectiveTenantId == null) {
                effectiveTenantId = UserContext.getTenantId();
            }
        }
        return R.ok(featureFlagService.evaluateForTenant(effectiveTenantId));
    }
}
