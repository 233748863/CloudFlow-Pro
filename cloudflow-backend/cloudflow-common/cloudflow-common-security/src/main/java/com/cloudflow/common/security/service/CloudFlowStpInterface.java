package com.cloudflow.common.security.service;

import cn.dev33.satoken.stp.StpInterface;
import cn.dev33.satoken.stp.StpUtil;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.security.core.TokenService;
import com.cloudflow.common.security.oauth2.OAuthContext;
import com.cloudflow.common.security.oauth2.OAuthTokens;
import com.cloudflow.common.security.portal.PortalContext;
import com.cloudflow.common.security.portal.PortalTokens;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Sa-Token 权限数据提供器。
 *
 * 角色取自强类型登录会话主体，内部权限按当前请求的租户套餐上限求交。
 */
@Component
public class CloudFlowStpInterface implements StpInterface {

    @Autowired
    private TokenService tokenService;

    @Autowired(required = false)
    private CurrentPermissionService currentPermissions;

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        if (OAuthTokens.LOGIN_TYPE.equals(loginType)) {
            return OAuthContext.permissions(loginId);
        }
        if (PortalTokens.LOGIN_TYPE.equals(loginType)) {
            return PortalContext.permissions(loginId);
        }
        if (!StpUtil.getLoginType().equals(loginType)) {
            return Collections.emptyList();
        }
        LoginSessionPrincipal principal = tokenService.getLoginUserByLoginId(loginId);
        if (principal == null) {
            return Collections.emptyList();
        }
        if (currentPermissions == null) {
            throw new ServiceException("租户套餐权限暂不可用，请稍后重试", 503);
        }
        return new ArrayList<>(currentPermissions.permissions(principal));
    }

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        if (!StpUtil.getLoginType().equals(loginType)) {
            return Collections.emptyList();
        }
        LoginSessionPrincipal principal = tokenService.getLoginUserByLoginId(loginId);
        if (principal == null || principal.getRoleKeys() == null) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>();
        for (String roleKey : principal.getRoleKeys()) {
            if (StringUtils.hasText(roleKey)) {
                result.add(roleKey.trim().toLowerCase(Locale.ROOT));
            }
        }
        return result;
    }
}
