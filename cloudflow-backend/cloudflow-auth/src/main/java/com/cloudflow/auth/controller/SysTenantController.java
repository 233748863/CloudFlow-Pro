package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.domain.dto.TenantStorageSummaryDTO;
import com.cloudflow.auth.domain.vo.SysTenantVO;
import com.cloudflow.auth.platform.PlatformAccessProperties;
import com.cloudflow.auth.platform.PlatformAccessService;
import com.cloudflow.auth.service.ISysTenantService;
import com.cloudflow.auth.tenantpackage.TenantAssignmentService;
import com.cloudflow.auth.tenantpackage.TenantProvisionResultVO;
import com.cloudflow.auth.tenantpackage.TenantSaveRequest;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.log.annotation.SysLog;
import com.cloudflow.common.ratelimiter.annotation.RateLimiter;
import com.cloudflow.common.ratelimiter.enums.LimitType;
import com.cloudflow.common.redis.core.SysConfigHelper;
import jakarta.validation.Valid;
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

@RestController
@RequestMapping({"/system/tenants", "/system/tenant"})
@RequiredArgsConstructor
public class SysTenantController {

    private final ISysTenantService sysTenantService;
    private final SysConfigHelper sysConfigHelper;
    private final PlatformAccessService platformAccess;
    private final PlatformAccessProperties platformAccessProperties;
    private final TenantAssignmentService assignments;

    private static final long DEFAULT_TENANT_ID_FALLBACK = 100000L;

    private long defaultTenantId() {
        return sysConfigHelper.getConfigLong("sys.tenant.defaultId", DEFAULT_TENANT_ID_FALLBACK);
    }

    private boolean isPlatformManagementTenant(Long tenantId) {
        Long managementTenantId = platformAccessProperties.configured()
                ? platformAccessProperties.getManagementTenantId() : null;
        return managementTenantId != null && managementTenantId.equals(tenantId);
    }

    @GetMapping({"", "/list"})
    @SaCheckPermission("system:tenant:list")
    public R<PageResult<SysTenantVO>> list(
            @RequestParam(required = false) String tenantCode,
            @RequestParam(required = false) String tenantName,
            @RequestParam(required = false) String contactName,
            @RequestParam(required = false) String status,
            PageQuery pageQuery) {
        platformAccess.requireRecent("system:tenant:list");
        Long excludeTenantId = platformAccessProperties.configured()
                ? platformAccessProperties.getManagementTenantId() : null;
        return R.ok(sysTenantService.selectTenantPage(tenantCode, tenantName, contactName, status, excludeTenantId, pageQuery));
    }

    @GetMapping("/{tenantId}")
    @SaCheckPermission("system:tenant:query")
    public R<SysTenantVO> getInfo(@PathVariable("tenantId") Long tenantId) {
        platformAccess.requireRecent("system:tenant:query");
        SysTenantVO tenant = sysTenantService.selectTenantDetailVO(tenantId);
        if (tenant == null) {
            return R.fail("租户不存在");
        }
        return R.ok(tenant);
    }

    @PostMapping
    @RepeatSubmit
    @SaCheckPermission("system:tenant:add")
    @RateLimiter(key = "auth:tenant:manage", time = 60, count = 20, limitType = LimitType.USER)
    @SysLog(value = "新增租户并一键初始化工作空间", logParams = false)
    public R<TenantProvisionResultVO> add(@RequestBody @Valid TenantSaveRequest request) {
        return R.ok(assignments.createAndProvision(request));
    }

    @PostMapping("/{tenantId}/provision")
    @RepeatSubmit
    @SaCheckPermission("system:tenant:edit")
    @RateLimiter(key = "auth:tenant:manage", time = 60, count = 20, limitType = LimitType.USER)
    @SysLog(value = "一键初始化企业租户工作空间", logParams = false)
    public R<TenantProvisionResultVO> provision(@PathVariable("tenantId") Long tenantId) {
        return R.ok(assignments.provisionExisting(tenantId));
    }

    @PutMapping
    @RepeatSubmit
    @SaCheckPermission("system:tenant:edit")
    @RateLimiter(key = "auth:tenant:manage", time = 60, count = 20, limitType = LimitType.USER)
    @SysLog(value = "修改租户及明确套餐覆盖", logParams = false)
    public R<Void> edit(@RequestBody @Valid TenantSaveRequest request) {
        assignments.update(request);
        return R.ok();
    }

    @DeleteMapping("/{tenantId}")
    @SaCheckPermission("system:tenant:remove")
    public R<Void> remove(@PathVariable("tenantId") Long tenantId) {
        platformAccess.requireRecent("system:tenant:remove");
        if (isPlatformManagementTenant(tenantId)) {
            return R.fail("平台管理租户不能删除");
        }
        if (tenantId == defaultTenantId()) {
            return R.fail("默认租户不能删除");
        }
        SysTenant tenant = sysTenantService.getById(tenantId);
        if (tenant == null) {
            return R.fail("租户不存在");
        }
        long activeUserCount = sysTenantService.countActiveUsers(tenantId);
        if (activeUserCount > 0) {
            return R.fail("租户下仍有 " + activeUserCount + " 个有效用户，无法删除");
        }
        boolean result = sysTenantService.removeById(tenantId);
        return result ? R.ok() : R.fail("删除租户失败");
    }

    @PutMapping("/{tenantId}/status")
    @RepeatSubmit
    @SaCheckPermission("system:tenant:edit")
    public R<Void> updateStatus(@PathVariable("tenantId") Long tenantId, @RequestParam("status") String status) {
        platformAccess.requireRecent("system:tenant:edit");
        if (isPlatformManagementTenant(tenantId)) {
            return R.fail("平台管理租户状态不能修改");
        }
        if (tenantId == defaultTenantId()) {
            return R.fail("默认租户状态不能修改");
        }
        SysTenant tenant = sysTenantService.getById(tenantId);
        if (tenant == null) {
            return R.fail("租户不存在");
        }
        tenant.setStatus(status);
        boolean result = sysTenantService.updateById(tenant);
        return result ? R.ok() : R.fail("更新租户状态失败");
    }

    @PostMapping("/{tenantId}/storage/refresh")
    @RepeatSubmit
    @SaCheckPermission("system:tenant:edit")
    public R<TenantStorageSummaryDTO> refreshTenantStorage(@PathVariable("tenantId") Long tenantId) {
        platformAccess.requireRecent("system:tenant:edit");
        SysTenant tenant = sysTenantService.getById(tenantId);
        if (tenant == null) {
            return R.fail("租户不存在");
        }
        return R.ok(sysTenantService.refreshTenantStorageSummary(tenantId));
    }
}
