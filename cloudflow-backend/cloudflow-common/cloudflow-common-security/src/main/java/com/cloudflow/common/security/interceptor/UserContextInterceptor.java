package com.cloudflow.common.security.interceptor;

import com.cloudflow.common.core.constant.SecurityConstants;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.context.UserDataScopeSnapshot;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.redis.core.UserDataScopeStore;
import com.cloudflow.common.security.cookie.AuthCookieSupport;
import com.cloudflow.common.security.core.TokenService;
import com.cloudflow.common.security.oauth2.OAuthPaths;
import com.cloudflow.common.security.portal.PortalPaths;
import com.cloudflow.common.security.service.CurrentPermissionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * 用户上下文拦截器。
 *
 * 将强类型 {@link LoginSessionPrincipal} 同步到 {@link UserContext}。
 */
@Component
public class UserContextInterceptor implements HandlerInterceptor {

    @Autowired
    private TokenService tokenService;

    @Autowired
    private CurrentPermissionService currentPermissions;

    @Autowired(required = false)
    private UserDataScopeStore userDataScopeStore;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (PortalPaths.portal(request.getRequestURI())) {
            return true;
        }
        if (OAuthPaths.offloaded(request.getRequestURI())) {
            return true;
        }
        if (UserContext.getUserId() != null) {
            return true;
        }

        String token = AuthCookieSupport.resolveRawToken(request);
        if (StringUtils.hasText(token)) {
            LoginSessionPrincipal principal = tokenService.verifyToken(token);
            if (principal != null) {
                refreshDynamicDataScope(principal);
                Set<String> effectivePermissions = currentPermissions.permissions(principal);
                principal.setPermissions(new LinkedHashSet<>(effectivePermissions));
                fillContext(principal, token);
                fillTenant(principal, request);
                return true;
            }
        }

        fillTenantFromTrustedInnerRequest(request);
        return true;
    }

    private void refreshDynamicDataScope(LoginSessionPrincipal principal) {
        if (userDataScopeStore == null || principal == null) {
            return;
        }
        Long userId = principal.getUserId();
        Long tenantId = principal.getTenantId();
        if (userId == null || tenantId == null) {
            return;
        }
        UserDataScopeSnapshot snapshot = userDataScopeStore.get(tenantId, userId);
        if (snapshot == null
                || !tenantId.equals(snapshot.getTenantId())
                || !userId.equals(snapshot.getUserId())
                || snapshot.getUserVersion() == null
                || principal.getUserVersion() == null
                || !Objects.equals(snapshot.getUserVersion().longValue(), principal.getUserVersion())) {
            return;
        }
        if (snapshot.getDsType() != null) {
            principal.setDataScope(snapshot.getDsType());
        }
        if (snapshot.getDsDeptIds() != null) {
            principal.setDsDeptIds(new ArrayList<>(snapshot.getDsDeptIds()));
        }
    }

    private void fillContext(LoginSessionPrincipal principal, String authToken) {
        UserContext.setAuthToken(authToken);

        if (principal.getUserId() != null) {
            UserContext.setUserId(principal.getUserId());
        }
        if (principal.getUsername() != null) {
            UserContext.setUserName(principal.getUsername());
        }
        if (principal.getDeptId() != null) {
            UserContext.setDeptId(principal.getDeptId());
        }
        if (principal.getDeptName() != null) {
            UserContext.setDeptName(principal.getDeptName());
        }
        if (principal.getRoleKeys() != null) {
            UserContext.setRoles(new HashSet<>(principal.getRoleKeys()));
        }
        if (principal.getPermissions() != null) {
            UserContext.setPermissions(new HashSet<>(principal.getPermissions()));
        }
        if (principal.getDataScope() != null) {
            UserContext.setDsType(principal.getDataScope());
        }
        if (principal.getDsDeptIds() != null) {
            UserContext.setDsDeptIds(new ArrayList<>(principal.getDsDeptIds()));
        }
    }

    private void fillTenant(LoginSessionPrincipal principal, HttpServletRequest request) {
        if (principal.getTenantId() != null) {
            UserContext.setTenantId(principal.getTenantId());
            return;
        }
        if (isTrustedInnerRequest(request)) {
            fillTenantFromTrustedInnerRequest(request);
            return;
        }
        throw new ServiceException("登录会话缺少租户信息", ErrorCodeConstants.UNAUTHORIZED);
    }

    private void fillTenantFromTrustedInnerRequest(HttpServletRequest request) {
        if (UserContext.getTenantId() != null) {
            return;
        }
        if (!isTrustedInnerRequest(request)) {
            return;
        }
        String tenantId = request.getHeader("X-Tenant-Id");
        if (StringUtils.hasText(tenantId)) {
            try {
                UserContext.setTenantId(Long.valueOf(tenantId));
            } catch (NumberFormatException ignored) {
            }
        }
    }

    private boolean isTrustedInnerRequest(HttpServletRequest request) {
        return request != null
                && request.getRequestURI().startsWith("/inner/")
                && SecurityConstants.INNER_CALL_VALUE.equals(
                request.getHeader(SecurityConstants.INNER_CALL_HEADER));
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        UserContext.clear();
    }
}
