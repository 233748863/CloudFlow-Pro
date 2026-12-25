package com.cloudflow.auth.service;

import com.cloudflow.auth.domain.SysDept;
import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.domain.dto.UserInfo;
import com.cloudflow.auth.domain.vo.LoginTokenVO;
import com.cloudflow.auth.mapper.SysDeptMapper;
import com.cloudflow.auth.mapper.SysUserMapper;
import com.cloudflow.common.core.context.UserDataScopeSnapshot;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.core.utils.IpUtils;
import com.cloudflow.common.security.cookie.AuthCookieSupport;
import com.cloudflow.common.security.core.TokenService;
import com.cloudflow.common.tenant.TenantBroker;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;

@Service
@RequiredArgsConstructor
public class LoginCompletionService {
    private final ISysUserService sysUserService;
    private final ILoginLogService loginLogService;
    private final SysUserMapper sysUserMapper;
    private final UserLoginHistoryService userLoginHistoryService;
    private final LoginRiskNoticeService loginRiskNoticeService;
    private final LoginLockService loginLockService;
    private final SysDeptMapper sysDeptMapper;
    private final ForcePasswordChangeService forcePasswordChangeService;
    private final UserDataScopeService userDataScopeService;
    private final TokenService tokenService;
    private final ILegalAgreementService legalAgreementService;

    public R<LoginTokenVO> completeLogin(
            SysUser user,
            SysTenant tenant,
            String legalReleaseCode,
            HttpServletRequest request,
            HttpServletResponse response,
            long startAt
    ) {
        return completeLogin(user, tenant, legalReleaseCode, request, response, startAt, false);
    }

    public R<LoginTokenVO> completeDetachedLogin(SysUser user, SysTenant tenant, String legalReleaseCode,
            HttpServletRequest request, long startAt) {
        return completeLogin(user, tenant, legalReleaseCode, request, null, startAt, true);
    }

    private R<LoginTokenVO> completeLogin(SysUser user, SysTenant tenant, String legalReleaseCode,
            HttpServletRequest request, HttpServletResponse response, long startAt, boolean detached) {
        UserInfo userInfo = TenantBroker.applyAs(tenant.getTenantId(),
                tenantId -> sysUserService.findUserInfo(user.getUserName(), tenantId));
        if (userInfo == null) {
            loginLogService.recordLoginFailure(
                    user.getUserName(),
                    user.getTenantId(),
                    request,
                    "用户信息异常",
                    System.currentTimeMillis() - startAt
            );
            return R.fail("用户信息异常");
        }

        String loginIp = IpUtils.getIpAddr(request);
        LocalDateTime loginTime = LocalDateTime.now();
        if (user.getVersion() == null || sysUserMapper.recordLogin(
                user.getUserId(), user.getTenantId(), user.getVersion(), loginIp, loginTime) != 1) {
            throw new ServiceException("账号或组织信息已变化，请重新登录", ErrorCodeConstants.UNAUTHORIZED);
        }
        UserLoginHistoryService.LoginRiskContext loginRiskContext = userLoginHistoryService.recordLogin(user, loginIp, loginTime);
        user.setLoginIp(loginIp);
        user.setLoginDate(loginTime);
        loginRiskNoticeService.notifyIfLocationChanged(user, loginRiskContext);
        loginLockService.clearFailures(user.getUserName(), tenant.getTenantId());

        String deptName = null;
        if (user.getDeptId() != null) {
            SysDept dept = sysDeptMapper.selectById(user.getDeptId());
            deptName = dept != null ? dept.getDeptName() : null;
        }
        boolean forcePasswordChange = forcePasswordChangeService.isRequired(user);
        UserDataScopeSnapshot dataScopeSnapshot = userDataScopeService.refresh(user.getUserId());

        LoginSessionPrincipal principal = LoginSessionPrincipal.builder()
                .userId(user.getUserId())
                .tenantId(user.getTenantId())
                .ownerTenantId(user.getTenantId())
                .tenantCode(tenant.getTenantCode())
                .tenantName(tenant.getTenantName())
                .deptId(user.getDeptId())
                .deptName(deptName)
                .username(user.getUserName())
                .nickName(user.getNickName())
                .avatar(user.getAvatar())
                .email(user.getEmail())
                .phonenumber(user.getPhonenumber())
                .sex(user.getSex())
                .status(user.getStatus())
                .userVersion(user.getVersion().longValue())
                .forcePasswordChange(forcePasswordChange)
                .roleKeys(userInfo.getRoles() == null ? new LinkedHashSet<>() : new LinkedHashSet<>(userInfo.getRoles()))
                .permissions(userInfo.getPermissions() == null ? new LinkedHashSet<>() : new LinkedHashSet<>(userInfo.getPermissions()))
                .dataScope(dataScopeSnapshot != null ? dataScopeSnapshot.getDsType() : null)
                .dsDeptIds(dataScopeSnapshot != null && dataScopeSnapshot.getDsDeptIds() != null
                        ? new ArrayList<>(dataScopeSnapshot.getDsDeptIds()) : new ArrayList<>())
                .ipaddr(loginIp)
                .build();

        String token = detached ? tokenService.createDetachedToken(principal) : tokenService.createToken(principal);
        try {
            loginLogService.recordLoginSuccess(
                    user.getUserName(),
                    user.getTenantId(),
                    request,
                    System.currentTimeMillis() - startAt
            );
            if (!detached) {
                AuthCookieSupport.addAuthCookies(request, response, token, tokenService.getExpirationSeconds());
            }
            legalAgreementService.recordConsent(user, legalReleaseCode, request, "LOGIN");

            LoginTokenVO result = LoginTokenVO.builder()
                    .token(token)
                    .forcePasswordChange(forcePasswordChange)
                    .requiresTotp(false)
                    .build();
            return R.ok(result);
        } catch (RuntimeException failure) {
            if (detached) {
                tokenService.deleteToken(token);
            }
            throw failure;
        }
    }
}
