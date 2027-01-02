package com.cloudflow.auth.saas.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.platform.PlatformAccessService;
import com.cloudflow.auth.saas.service.TenantUsageMeteringService;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * 租户六维资源用量计量与超额预警控制器。
 */
@RestController
@RequestMapping("/system/usage")
@RequiredArgsConstructor
public class TenantUsageController {

    private final TenantUsageMeteringService meteringService;
    private final PlatformAccessService platformAccess;

    @GetMapping("/overview")
    @SaCheckPermission("system:tenant:list")
    public R<TenantUsageMeteringService.TenantUsageOverviewVO> overview(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam(value = "days", defaultValue = "14") int days) {
        Long resolved = resolveTargetTenant(tenantId);
        return R.ok(meteringService.getOverview(resolved, days));
    }

    @PostMapping("/refresh")
    @RepeatSubmit
    @SysLog("刷新租户六维资源用量计量")
    @SaCheckPermission("system:tenant:edit")
    public R<Integer> refresh(@RequestParam(value = "tenantId", required = false) Long tenantId) {
        platformAccess.requireRecent("system:tenant:edit");
        if (tenantId != null && tenantId > 0) {
            return R.ok(meteringService.aggregateForTenant(tenantId, LocalDate.now()));
        }
        return R.ok(meteringService.aggregateAllActiveTenants(LocalDate.now()));
    }

    @GetMapping("/alerts")
    @SaCheckPermission("system:tenant:list")
    public R<List<TenantUsageMeteringService.QuotaAlertVO>> alerts(
            @RequestParam(value = "tenantId", required = false) Long tenantId,
            @RequestParam(value = "periodMonth", required = false) String periodMonth) {
        Long resolved = resolveTargetTenant(tenantId);
        return R.ok(meteringService.listAlerts(resolved, periodMonth));
    }

    private Long resolveTargetTenant(Long requestedTenantId) {
        if (requestedTenantId != null && requestedTenantId > 0) {
            platformAccess.requireRecent("system:tenant:list");
            return requestedTenantId;
        }
        Long tid = TenantContext.getTenantId();
        return tid != null ? tid : UserContext.getTenantId();
    }
}
