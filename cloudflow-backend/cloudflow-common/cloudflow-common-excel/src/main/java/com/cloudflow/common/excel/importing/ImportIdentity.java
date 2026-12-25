package com.cloudflow.common.excel.importing;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.security.core.TokenService;

import java.util.Objects;
import java.util.Set;

public class ImportIdentity {
    private final TokenService tokens;

    public ImportIdentity(TokenService tokens) {
        this.tokens = tokens;
    }

    public record Operator(long tenantId, long userId, String name) { }

    public Operator require() {
        String token = UserContext.getAuthToken();
        LoginSessionPrincipal session = token == null ? null : tokens.verifyToken(token);
        if (session == null || UserContext.getUserId() == null || UserContext.getTenantId() == null
                || !Objects.equals(UserContext.getUserId(), session.getUserId())
                || !Objects.equals(UserContext.getTenantId(), session.getTenantId())) {
            throw new ServiceException("导入需要有效登录身份，请重新登录后重试", 403);
        }
        UserContext.setPermissions(session.getPermissions() == null ? Set.of() : Set.copyOf(session.getPermissions()));
        UserContext.setRoles(session.getRoleKeys() == null ? Set.of() : Set.copyOf(session.getRoleKeys()));
        String name = session.getUsername() != null ? session.getUsername() : String.valueOf(UserContext.getUserId());
        UserContext.setUserName(name);
        return new Operator(UserContext.getTenantId(), UserContext.getUserId(), name);
    }

    public Operator require(String permission) {
        Operator operator = require();
        if (!ImportRegistry.hasPermission(permission)) {
            throw new ServiceException("无权执行该导入操作", 403);
        }
        return operator;
    }
}
