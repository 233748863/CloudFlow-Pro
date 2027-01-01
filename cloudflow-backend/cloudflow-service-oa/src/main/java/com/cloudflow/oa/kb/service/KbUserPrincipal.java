package com.cloudflow.oa.kb.service;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.tenant.TenantContext;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * 知识空间权限评估使用的当前用户身份快照。
 */
public class KbUserPrincipal {

    private final Long tenantId;
    private final Long userId;
    private final String userName;
    private final Long deptId;
    private final String deptName;
    private final Set<String> roleKeys;

    public KbUserPrincipal(Long tenantId,
                           Long userId,
                           String userName,
                           Long deptId,
                           String deptName,
                           Set<String> roleKeys) {
        this.tenantId = tenantId;
        this.userId = userId;
        this.userName = userName;
        this.deptId = deptId;
        this.deptName = deptName;
        this.roleKeys = roleKeys == null
                ? Collections.emptySet()
                : Collections.unmodifiableSet(new LinkedHashSet<>(roleKeys));
    }

    public static KbUserPrincipal fromCurrentContext() {
        Long tenantId = TenantContext.getTenantId();
        if (tenantId == null) {
            tenantId = UserContext.getTenantId();
        }
        if (tenantId == null) {
            throw new ServiceException("租户上下文缺失", 400);
        }
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw new ServiceException("当前登录用户上下文缺失", 401);
        }
        String userName = StringUtils.hasText(UserContext.getUserName())
                ? UserContext.getUserName()
                : String.valueOf(userId);
        Long deptId = UserContext.getDeptId();
        String deptName = UserContext.getDeptName() != null ? UserContext.getDeptName() : "";
        Set<String> roles = UserContext.getRoles();
        return new KbUserPrincipal(tenantId, userId, userName, deptId, deptName, roles);
    }

    public Long getTenantId() {
        return tenantId;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUserName() {
        return userName;
    }

    public Long getDeptId() {
        return deptId;
    }

    public String getDeptName() {
        return deptName;
    }

    public Set<String> getRoleKeys() {
        return roleKeys;
    }
}
