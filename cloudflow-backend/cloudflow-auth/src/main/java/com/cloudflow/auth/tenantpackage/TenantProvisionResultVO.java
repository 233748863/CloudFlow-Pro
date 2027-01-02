package com.cloudflow.auth.tenantpackage;

import java.io.Serializable;

/**
 * 新企业租户一键初始化（开户引导）执行结果视图。
 */
public record TenantProvisionResultVO(
        Long tenantId,
        String tenantCode,
        Long rootDeptId,
        Long adminRoleId,
        Long adminUserId,
        String adminUsername,
        String initialPasswordOneTime,
        int menusBoundCount,
        int dictTypesCloned,
        int dictDataCloned,
        boolean alreadyProvisioned) implements Serializable {
}
