package com.cloudflow.common.security.service;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.security.core.TokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.Set;

/** Requires a live employee session, including on internal multipart endpoints. */
@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequiredArgsConstructor
public class PortalFinanceActor {
    private final TokenService tokens;
    private final CurrentPermissionService permissions;

    public void require() {
        LoginSessionPrincipal identity = tokens.verifyToken(UserContext.getAuthToken());
        if (identity == null || UserContext.getUserId() == null || UserContext.getTenantId() == null
                || UserContext.getUserName() == null || UserContext.getUserName().isBlank()
                || !Objects.equals(identity.getUserId(), UserContext.getUserId())
                || !Objects.equals(identity.getTenantId(), UserContext.getTenantId())
                || !Objects.equals(identity.getUsername(), UserContext.getUserName())) {
            throw new ServiceException("请使用有效的内部账号登录后办理财务公开", 401);
        }
        Set<String> granted = permissions.permissions(identity);
        if (!granted.contains("crm:portal-finance:manage") && !granted.contains("*:*:*")) {
            throw new ServiceException("无权办理财务公开", 403);
        }
    }
}
