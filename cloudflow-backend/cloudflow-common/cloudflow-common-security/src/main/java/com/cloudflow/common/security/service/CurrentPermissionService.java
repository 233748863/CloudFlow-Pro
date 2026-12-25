package com.cloudflow.common.security.service;

import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.permission.PermissionIntersection;
import com.cloudflow.common.core.permission.PlatformPermissionPolicy;
import com.cloudflow.common.core.permission.TenantPermissionPolicy;
import com.cloudflow.common.core.permission.TenantPermissionPolicy.Entitlement;
import com.cloudflow.common.core.security.LoginSessionPrincipal;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class CurrentPermissionService {
    private static final String CACHE_KEY = CurrentPermissionService.class.getName() + ".entitlement.";
    private final TenantPermissionPolicy policy;
    private final ObjectProvider<PlatformPermissionPolicy> platformPolicies;

    public CurrentPermissionService(TenantPermissionPolicy policy) {
        this(policy, null);
    }

    @Autowired
    public CurrentPermissionService(TenantPermissionPolicy policy, ObjectProvider<PlatformPermissionPolicy> platformPolicies) {
        this.policy = policy;
        this.platformPolicies = platformPolicies;
    }

    public Entitlement current(Long tenantId) {
        if (tenantId == null || tenantId <= 0L) {
            throw unavailable();
        }
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return policy.current(tenantId);
        }
        synchronized (attributes.getRequest()) {
            String key = CACHE_KEY + tenantId;
            Object cached = attributes.getRequest().getAttribute(key);
            if (cached instanceof Entitlement entitlement) {
                return entitlement;
            }
            Entitlement entitlement = policy.current(tenantId);
            attributes.getRequest().setAttribute(key, entitlement);
            return entitlement;
        }
    }

    public Set<String> permissions(Long tenantId, Collection<String> rolePermissions) {
        Entitlement entitlement = current(tenantId);
        return PermissionIntersection.retain(rolePermissions, entitlement.restricted() ? entitlement.permissions() : null);
    }

    public Set<String> internalPermissions(Long userId, Long tenantId, Collection<String> rolePermissions) {
        Entitlement entitlement = current(tenantId);
        if (!entitlement.restricted()) {
            return PermissionIntersection.retain(rolePermissions, null);
        }
        Set<String> ceiling = new TreeSet<>(entitlement.permissions());
        ceiling.addAll(controlPermissions(userId, tenantId));
        return PermissionIntersection.retain(rolePermissions, ceiling);
    }

    public Set<String> controlPermissions(Long userId, Long tenantId) {
        if (platformPolicies == null || userId == null || tenantId == null) {
            return Set.of();
        }
        PlatformPermissionPolicy platform = platformPolicies.getIfAvailable();
        return platform == null ? Set.of() : platform.controlPermissions(userId, tenantId);
    }

    public Set<String> permissions(LoginSessionPrincipal principal) {
        if (principal == null) {
            return Set.of();
        }
        List<String> rolePermissions = new ArrayList<>();
        if (principal.getPermissions() != null) {
            for (String permission : principal.getPermissions()) {
                if (permission != null && !permission.isBlank()) {
                    rolePermissions.add(permission.trim());
                }
            }
        }
        Long tenantId = principal.getTenantId();
        if (tenantId == null || tenantId <= 0L) {
            throw unavailable();
        }
        Long userId = principal.getUserId();
        if (userId != null && userId <= 0L) {
            throw unavailable();
        }
        return internalPermissions(userId, tenantId, rolePermissions);
    }

    private static ServiceException unavailable() {
        return new ServiceException("租户套餐权限暂不可用，请稍后重试", 503);
    }
}
