package com.cloudflow.auth.service.impl;

import com.cloudflow.auth.domain.SysMenu;
import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.domain.dto.AuthSessionLoginDTO;
import com.cloudflow.auth.domain.dto.AuthSessionTotpDTO;
import com.cloudflow.auth.domain.dto.UserInfo;
import com.cloudflow.auth.domain.vo.AuthBootstrapVO;
import com.cloudflow.auth.domain.vo.AuthMenuNodeVO;
import com.cloudflow.auth.domain.vo.AuthSessionLoginVO;
import com.cloudflow.auth.domain.vo.AuthTenantOptionVO;
import com.cloudflow.auth.domain.vo.AuthUserProfileVO;
import com.cloudflow.auth.domain.vo.LegalReleaseVO;
import com.cloudflow.auth.domain.vo.LoginTokenVO;
import com.cloudflow.auth.domain.vo.ProfileWorkspaceVO;
import com.cloudflow.auth.domain.vo.TotpStatusVO;
import com.cloudflow.auth.im.ImBindingAccounts;
import com.cloudflow.auth.mapper.AuthSessionMapper;
import com.cloudflow.auth.platform.PlatformAccessProperties;
import com.cloudflow.auth.platform.PlatformAccessService;
import com.cloudflow.auth.service.UserDataScopeService;
import com.cloudflow.auth.service.AuthSessionService;
import com.cloudflow.auth.service.CaptchaService;
import com.cloudflow.auth.service.ForcePasswordChangeService;
import com.cloudflow.auth.service.ILegalAgreementService;
import com.cloudflow.auth.service.ILoginLogService;
import com.cloudflow.auth.service.ISysMenuService;
import com.cloudflow.auth.service.ISysUserBlacklistService;
import com.cloudflow.auth.service.ISysUserService;
import com.cloudflow.auth.service.LoginCompletionService;
import com.cloudflow.auth.service.LoginLockService;
import com.cloudflow.auth.service.PasswordService;
import com.cloudflow.auth.service.TotpService;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.core.utils.IpUtils;
import com.cloudflow.common.redis.core.SysConfigHelper;
import com.cloudflow.common.security.cookie.AuthCookieSupport;
import com.cloudflow.common.security.core.TokenService;
import com.cloudflow.common.security.service.CurrentPermissionService;
import com.cloudflow.common.tenant.TenantBroker;
import com.cloudflow.common.tenant.TenantConfigProperties;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 统一会话认证与单接口引导服务实现
 */
@Service
@RequiredArgsConstructor
public class AuthSessionServiceImpl implements AuthSessionService {

    private final AuthSessionMapper authSessionMapper;
    private final CaptchaService captchaService;
    private final LoginLockService loginLockService;
    private final ILoginLogService loginLogService;
    private final ILegalAgreementService legalAgreementService;
    private final PasswordService passwordService;
    private final ISysUserBlacklistService userBlacklistService;
    private final TotpService totpService;
    private final LoginCompletionService loginCompletionService;
    private final ISysUserService sysUserService;
    private final ISysMenuService sysMenuService;
    private final ForcePasswordChangeService forcePasswordChangeService;
    private final CurrentPermissionService currentPermissions;
    private final TokenService tokenService;
    private final TenantConfigProperties tenantConfigProperties;
    private final SysConfigHelper sysConfigHelper;
    private final UserDataScopeService userDataScopeService;
    private final ImBindingAccounts imBindingAccounts;
    private final PlatformAccessProperties platformAccessProperties;

    @Value("${cloudflow.totp.enabled:false}")
    private boolean totpFeatureEnabled;

    @Override
    public AuthBootstrapVO getBootstrap(String tenantCode) {
        LocalDateTime now = LocalDateTime.now();
        List<AuthTenantOptionVO> rawTenants = TenantBroker.applyWithoutTenant(
                ignored -> authSessionMapper.selectActiveTenants(now));
        List<AuthTenantOptionVO> tenants = enrichAndSortTenants(rawTenants);
        String resolvedTenantCode = StringUtils.hasText(tenantCode) ? tenantCode.trim() : null;
        if (resolvedTenantCode == null && !tenants.isEmpty()) {
            resolvedTenantCode = resolveDefaultBusinessTenantCode(tenants);
        }

        LegalReleaseVO legalRelease = null;
        if (StringUtils.hasText(resolvedTenantCode)) {
            try {
                legalRelease = legalAgreementService.getActiveRelease(resolvedTenantCode);
            } catch (RuntimeException ignored) {
                legalRelease = null;
            }
        }

        AuthBootstrapVO vo = new AuthBootstrapVO();
        vo.setTenants(tenants);
        vo.setDefaultTenantCode(resolvedTenantCode);
        vo.setLegalRelease(legalRelease);
        vo.setCaptchaEnabled(captchaService.isCaptchaEnabled());
        vo.setTotpFeatureEnabled(totpFeatureEnabled);
        vo.setPasswordMinLength(8);
        return vo;
    }

    @Override
    public AuthSessionLoginVO login(AuthSessionLoginDTO dto,
                                    HttpServletRequest request,
                                    HttpServletResponse response) {
        long startAt = System.currentTimeMillis();
        String username = trimValue(dto.getUsername());
        String tenantCode = trimValue(dto.getTenantCode());
        String clientIp = IpUtils.getIpAddr(request);

        if (!captchaService.validatePassToken(dto.getCaptchaToken(), clientIp)) {
            loginLogService.recordLoginFailure(username, tenantConfigProperties.getDefaultTenantId(),
                    request, "验证码失效或错误，请重新验证", System.currentTimeMillis() - startAt);
            throw new ServiceException("验证码失效或错误，请重新验证", ErrorCodeConstants.BAD_REQUEST);
        }

        SysTenant tenant = TenantBroker.applyWithoutTenant(
                ignored -> authSessionMapper.selectTenantByCode(tenantCode));
        String tenantError = validateTenantAvailable(tenant);
        if (tenantError != null) {
            loginLogService.recordLoginFailure(username, tenantConfigProperties.getDefaultTenantId(),
                    request, tenantError, System.currentTimeMillis() - startAt);
            throw new ServiceException(tenantError, ErrorCodeConstants.BAD_REQUEST);
        }

        return TenantBroker.applyAs(tenant.getTenantId(), targetTenantId -> {
            if (loginLockService.isLocked(username, targetTenantId)) {
                loginLogService.recordLoginFailure(username, targetTenantId,
                        request, "账号已锁定", System.currentTimeMillis() - startAt);
                int lockMinutes = sysConfigHelper.getConfigInt("sys.user.login.lockTime", 15);
                throw new ServiceException("登录失败次数过多，账号已锁定 " + lockMinutes + " 分钟，请稍后再试",
                        ErrorCodeConstants.BAD_REQUEST);
            }

            try {
                legalAgreementService.assertCurrentReleaseAccepted(tenant, dto.getLegalReleaseCode());
            } catch (ServiceException ex) {
                loginLogService.recordLoginFailure(username, targetTenantId,
                        request, ex.getMessage(), System.currentTimeMillis() - startAt);
                throw ex;
            }

            SysUser user = TenantBroker.applyWithoutTenant(
                    ignored -> authSessionMapper.selectUserByUsernameAndTenant(username, targetTenantId));
            if (user == null || Integer.valueOf(1).equals(user.getDeleted()) || !"0".equals(user.getStatus())) {
                loginLogService.recordLoginFailure(username, targetTenantId,
                        request, "账号不存在或状态异常", System.currentTimeMillis() - startAt);
                throw new ServiceException("用户名或密码错误", ErrorCodeConstants.BAD_REQUEST);
            }

            if (!passwordService.matchesPassword(dto.getPassword(), user.getPassword())) {
                loginLockService.recordFailure(username, user.getTenantId());
                loginLogService.recordLoginFailure(username, user.getTenantId(),
                        request, "密码错误", System.currentTimeMillis() - startAt);
                throw new ServiceException("用户名或密码错误", ErrorCodeConstants.BAD_REQUEST);
            }

            if (userBlacklistService.isBanned(user.getUserId())) {
                loginLogService.recordLoginFailure(username, user.getTenantId(),
                        request, "用户已被拉黑", System.currentTimeMillis() - startAt);
                throw new ServiceException("账号已被限制登录，请联系管理员", ErrorCodeConstants.FORBIDDEN);
            }

            if (totpService.isEnabled(user.getUserId(), user.getTenantId())) {
                String tempToken = totpService.issueLoginChallenge(user, dto.getLegalReleaseCode(), startAt);
                AuthSessionLoginVO challenge = new AuthSessionLoginVO();
                challenge.setRequiresTotp(true);
                challenge.setTempToken(tempToken);
                challenge.setUserEmailMasked(maskAccount(user));
                return challenge;
            }

            return finalizeSession(user, tenant, dto.getLegalReleaseCode(), request, response, startAt);
        });
    }

    @Override
    public AuthSessionLoginVO verifyTotp(AuthSessionTotpDTO dto,
                                         HttpServletRequest request,
                                         HttpServletResponse response) {
        TotpService.PendingLoginChallenge challenge = totpService.claimLoginChallenge(trimValue(dto.getTempToken()));
        TotpService.LoginChallengePayload payload = challenge.payload();
        SysUser user = TenantBroker.applyWithoutTenant(
                ignored -> authSessionMapper.selectUserByIdAndTenant(payload.userId(), payload.tenantId()));
        SysTenant tenant = TenantBroker.applyWithoutTenant(
                ignored -> authSessionMapper.selectTenantById(payload.tenantId()));
        String tenantError = validateTenantAvailable(tenant);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted())
                || !"0".equals(user.getStatus()) || tenantError != null) {
            throw new ServiceException("账号状态已变更，请重新登录", ErrorCodeConstants.BAD_REQUEST);
        }
        return TenantBroker.applyAs(tenant.getTenantId(), targetTenantId -> {
            if (userBlacklistService.isBanned(user.getUserId())) {
                throw new ServiceException("账号已被限制登录，请联系管理员", ErrorCodeConstants.FORBIDDEN);
            }
            if (!totpService.verifyLoginCode(user.getUserId(), user.getTenantId(), dto.getCode())) {
                loginLockService.recordFailure(user.getUserName(), user.getTenantId());
                loginLogService.recordLoginFailure(user.getUserName(), user.getTenantId(),
                        request, "动态验证码错误", System.currentTimeMillis() - payload.startedAt());
                throw new ServiceException("动态验证码错误，请重新核对后重试", ErrorCodeConstants.BAD_REQUEST);
            }
            return finalizeSession(user, tenant, payload.legalReleaseCode(), request, response, payload.startedAt());
        });
    }

    @Override
    public AuthSessionLoginVO getCurrentSession(HttpServletRequest request,
                                                HttpServletResponse response) {
        String rawToken = resolveRawToken(request);
        LoginSessionPrincipal principal = tokenService.verifyToken(rawToken);
        if (principal == null) {
            throw new ServiceException("会话已失效，请重新登录", ErrorCodeConstants.UNAUTHORIZED);
        }
        Long userId = principal.getUserId();
        Long sessionTenantId = principal.getTenantId();
        Long ownerTenantId = principal.getOwnerTenantId();
        Long accountTenantId = ownerTenantId != null ? ownerTenantId : sessionTenantId;
        if (userId == null || sessionTenantId == null || accountTenantId == null) {
            throw new ServiceException("会话身份无效", ErrorCodeConstants.UNAUTHORIZED);
        }

        SysUser user = TenantBroker.applyWithoutTenant(
                ignored -> authSessionMapper.selectUserByIdAndTenant(userId, accountTenantId));
        if (user == null || Integer.valueOf(1).equals(user.getDeleted()) || !"0".equals(user.getStatus())) {
            throw new ServiceException("用户信息不存在或已停用", ErrorCodeConstants.UNAUTHORIZED);
        }
        SysTenant activeTenant = TenantBroker.applyWithoutTenant(
                ignored -> authSessionMapper.selectTenantById(sessionTenantId));

        UserInfo userInfo = TenantBroker.applyAs(accountTenantId,
                tid -> sysUserService.findUserInfo(user.getUserName(), tid));
        if (userInfo == null) {
            throw new ServiceException("用户权限加载失败", ErrorCodeConstants.UNAUTHORIZED);
        }

        List<String> roles = extractStringList(principal.getRoleKeys(), userInfo.getRoles());
        List<String> rawPermissions = extractStringList(principal.getPermissions(), userInfo.getPermissions());
        boolean platformAdmin = platformAccessProperties.permits(userId, accountTenantId);
        boolean inPlatformControlSpace = platformAccessProperties.permits(userId, sessionTenantId);
        List<String> effectivePermissions = filterExposedPermissions(
                currentPermissions.internalPermissions(userId, sessionTenantId, rawPermissions),
                platformAdmin,
                inPlatformControlSpace);

        List<com.cloudflow.auth.domain.vo.SysMenuTreeVO> menuEntities = loadMenusForSession(
                userId, sessionTenantId, roles, effectivePermissions);
        List<AuthMenuNodeVO> menus = convertMenuTree(menuEntities);

        AuthCookieSupport.addAuthCookies(request, response, rawToken, tokenService.getExpirationSeconds());

        boolean forcePasswordChange = forcePasswordChangeService.isRequired(user);
        TotpStatusVO totpStatus = totpService.getStatus(user.getUserId(), user.getTenantId());
        AuthUserProfileVO profile = buildProfile(user, activeTenant, sessionTenantId,
                principal.getDeptId(), roles, forcePasswordChange,
                totpStatus != null && totpStatus.enabled());

        AuthSessionLoginVO vo = new AuthSessionLoginVO();
        vo.setRequiresTotp(false);
        vo.setToken(rawToken);
        vo.setForcePasswordChange(forcePasswordChange);
        vo.setUser(profile);
        vo.setRoles(roles);
        vo.setPermissions(effectivePermissions);
        vo.setMenus(menus);
        return vo;
    }

    @Override
    public void logout(HttpServletRequest request, HttpServletResponse response) {
        String rawToken = resolveRawToken(request);
        LoginSessionPrincipal principal = tokenService.verifyToken(rawToken);
        if (principal != null) {
            String username = principal.getUsername();
            Long userId = principal.getUserId();
            Long tenantId = principal.getTenantId();
            if (username != null) {
                if (tenantId != null) {
                    sysUserService.evictUserInfoCache(username, tenantId);
                } else {
                    sysUserService.evictUserInfoCache(username);
                }
            }
            if (userId != null) {
                sysMenuService.evictUserMenuCache(userId);
                userDataScopeService.clear(tenantId, userId);
            }
        }
        if (StringUtils.hasText(rawToken)) {
            tokenService.deleteToken(rawToken);
        }
        AuthCookieSupport.clearAuthCookies(request, response);
    }

    @Override
    public ProfileWorkspaceVO getProfileWorkspace(HttpServletRequest request) {
        String rawToken = resolveRawToken(request);
        LoginSessionPrincipal principal = tokenService.verifyToken(rawToken);
        if (principal == null || principal.getUserId() == null) {
            throw new ServiceException("会话已失效，请重新登录", ErrorCodeConstants.UNAUTHORIZED);
        }
        Long userId = principal.getUserId();
        Long sessionTenantId = principal.getTenantId();
        Long accountTenantId = principal.getOwnerTenantId() != null ? principal.getOwnerTenantId() : sessionTenantId;
        SysUser user = TenantBroker.applyWithoutTenant(
                ignored -> authSessionMapper.selectUserByIdAndTenant(userId, accountTenantId));
        if (user == null) {
            throw new ServiceException("用户不存在", ErrorCodeConstants.NOT_FOUND);
        }
        SysTenant activeTenant = TenantBroker.applyWithoutTenant(
                ignored -> authSessionMapper.selectTenantById(sessionTenantId));
        List<String> roles = principal.getRoleKeys() != null
                ? new ArrayList<>(principal.getRoleKeys()) : Collections.emptyList();
        boolean forcePasswordChange = forcePasswordChangeService.isRequired(user);
        TotpStatusVO totp = totpService.getStatus(user.getUserId(), user.getTenantId());
        AuthUserProfileVO profile = buildProfile(user, activeTenant, sessionTenantId,
                principal.getDeptId(), roles, forcePasswordChange, totp != null && totp.enabled());

        boolean imConfigured = false;
        boolean imBound = false;
        String imExternalUserId = null;
        String imDisplayName = null;
        try {
            ImBindingAccounts.Overview overview = imBindingAccounts.overview();
            if (overview != null) {
                imConfigured = overview.canBind() || overview.binding() != null;
                imBound = overview.binding() != null;
                if (overview.binding() != null) {
                    imExternalUserId = overview.binding().externalAccount();
                    imDisplayName = overview.binding().externalAccount();
                }
            }
        } catch (RuntimeException ignored) {
            imConfigured = false;
        }

        long activeOauthGrantCount = 0L;
        try {
            activeOauthGrantCount = TenantBroker.applyWithoutTenant(
                    ignored -> authSessionMapper.countActiveOAuthGrants(sessionTenantId, userId));
        } catch (RuntimeException ignored) {
            activeOauthGrantCount = 0L;
        }

        return ProfileWorkspaceVO.builder()
                .profile(profile)
                .totp(totp)
                .imConfigured(imConfigured)
                .imBound(imBound)
                .imExternalUserId(imExternalUserId)
                .imDisplayName(imDisplayName)
                .activeOauthGrantCount(activeOauthGrantCount)
                .build();
    }

    private AuthSessionLoginVO finalizeSession(SysUser user,
                                               SysTenant tenant,
                                               String legalReleaseCode,
                                               HttpServletRequest request,
                                               HttpServletResponse response,
                                               long startAt) {
        R<LoginTokenVO> completion = TenantBroker.applyAs(tenant.getTenantId(),
                tid -> loginCompletionService.completeLogin(
                        user, tenant, legalReleaseCode, request, response, startAt));
        if (completion == null || !completion.isSuccess() || completion.getData() == null) {
            String message = completion != null && StringUtils.hasText(completion.getMsg())
                    ? completion.getMsg() : "登录失败，请稍后重试";
            throw new ServiceException(message, ErrorCodeConstants.INTERNAL_SERVER_ERROR);
        }

        LoginTokenVO tokenData = completion.getData();
        String token = tokenData.getToken();
        boolean forcePasswordChange = Boolean.TRUE.equals(tokenData.getForcePasswordChange());

        UserInfo userInfo = TenantBroker.applyAs(tenant.getTenantId(),
                tid -> sysUserService.findUserInfo(user.getUserName(), tid));
        List<String> roles = userInfo != null && userInfo.getRoles() != null
                ? new ArrayList<>(userInfo.getRoles()) : Collections.emptyList();
        List<String> rawPermissions = userInfo != null && userInfo.getPermissions() != null
                ? new ArrayList<>(userInfo.getPermissions()) : Collections.emptyList();
        boolean platformAdmin = platformAccessProperties.permits(user.getUserId(), user.getTenantId());
        boolean inPlatformControlSpace = platformAccessProperties.permits(user.getUserId(), tenant.getTenantId());
        List<String> effectivePermissions = filterExposedPermissions(
                currentPermissions.internalPermissions(user.getUserId(), tenant.getTenantId(), rawPermissions),
                platformAdmin,
                inPlatformControlSpace);
        List<com.cloudflow.auth.domain.vo.SysMenuTreeVO> menuEntities = loadMenusForSession(
                user.getUserId(), tenant.getTenantId(), roles, effectivePermissions);

        TotpStatusVO totpStatus = totpService.getStatus(user.getUserId(), user.getTenantId());
        AuthUserProfileVO profile = buildProfile(user, tenant, tenant.getTenantId(),
                user.getDeptId(), roles, forcePasswordChange,
                totpStatus != null && totpStatus.enabled());

        AuthSessionLoginVO vo = new AuthSessionLoginVO();
        vo.setRequiresTotp(false);
        vo.setToken(token);
        vo.setForcePasswordChange(forcePasswordChange);
        vo.setUser(profile);
        vo.setRoles(roles);
        vo.setPermissions(effectivePermissions);
        vo.setMenus(convertMenuTree(menuEntities));
        return vo;
    }

    private List<com.cloudflow.auth.domain.vo.SysMenuTreeVO> loadMenusForSession(
            Long userId,
            Long tenantId,
            List<String> roles,
            List<String> effectivePermissions) {
        Long prevUserId = UserContext.getUserId();
        Long prevTenantId = UserContext.getTenantId();
        Set<String> prevRoles = UserContext.getRoles();
        Set<String> prevPermissions = UserContext.getPermissions();
        try {
            UserContext.setUserId(userId);
            UserContext.setTenantId(tenantId);
            UserContext.setRoles(roles == null ? Collections.emptySet() : new LinkedHashSet<>(roles));
            UserContext.setPermissions(new LinkedHashSet<>(effectivePermissions));
            return TenantBroker.applyAs(tenantId, ignored -> sysMenuService.selectMenuTreeByUserId(userId));
        } finally {
            UserContext.setUserId(prevUserId);
            UserContext.setTenantId(prevTenantId);
            UserContext.setRoles(prevRoles);
            UserContext.setPermissions(prevPermissions);
        }
    }

    private AuthUserProfileVO buildProfile(SysUser user,
                                           SysTenant tenant,
                                           Long activeTenantId,
                                           Long activeDeptId,
                                           List<String> roles,
                                           boolean forcePasswordChange,
                                           boolean totpEnabled) {
        AuthUserProfileVO profile = new AuthUserProfileVO();
        profile.setUserId(user.getUserId());
        profile.setUserName(user.getUserName());
        profile.setNickName(StringUtils.hasText(user.getNickName()) ? user.getNickName() : user.getUserName());
        profile.setEmail(user.getEmail());
        profile.setPhone(user.getPhonenumber());
        profile.setAvatar(user.getAvatar());
        profile.setRole(!roles.isEmpty() ? roles.get(0).toUpperCase() : "USER");
        Long effectiveDeptId = activeDeptId != null ? activeDeptId : user.getDeptId();
        profile.setDeptId(effectiveDeptId);
        if (effectiveDeptId != null) {
            String deptName = TenantBroker.applyWithoutTenant(
                    ignored -> authSessionMapper.selectDeptNameById(effectiveDeptId, activeTenantId));
            profile.setDeptName(deptName);
        }
        boolean platformAdmin = platformAccessProperties.permits(user.getUserId(), user.getTenantId());
        boolean impersonatingTenant = platformAdmin && !Objects.equals(activeTenantId, user.getTenantId());
        profile.setTenantId(activeTenantId);
        profile.setOwnerTenantId(user.getTenantId());
        profile.setPlatformAdmin(platformAdmin);
        profile.setImpersonatingTenant(impersonatingTenant);
        profile.setPlatformTenantId(platformAdmin ? user.getTenantId() : null);
        if (impersonatingTenant) {
            SysTenant platformTenant = TenantBroker.applyWithoutTenant(
                    ignored -> authSessionMapper.selectTenantById(user.getTenantId()));
            profile.setPlatformTenantName(platformTenant != null ? platformTenant.getTenantName() : null);
        } else if (platformAdmin && tenant != null) {
            profile.setPlatformTenantName(tenant.getTenantName());
        }
        if (tenant != null) {
            profile.setTenantCode(tenant.getTenantCode());
            profile.setTenantName(tenant.getTenantName());
        }
        profile.setStatus(user.getStatus());
        profile.setForcePasswordChange(forcePasswordChange);
        profile.setTotpEnabled(totpEnabled);
        profile.setCreateTime(user.getCreateTime());
        return profile;
    }

    private List<AuthTenantOptionVO> enrichAndSortTenants(List<AuthTenantOptionVO> source) {
        if (source == null || source.isEmpty()) {
            return Collections.emptyList();
        }
        Long managementTenantId = platformAccessProperties.configured()
                ? platformAccessProperties.getManagementTenantId() : null;
        Long defaultTenantId = tenantConfigProperties.getDefaultTenantId();
        List<AuthTenantOptionVO> ordered = new ArrayList<>(source.size());
        for (AuthTenantOptionVO item : source) {
            if (item == null) {
                continue;
            }
            item.setPlatform(managementTenantId != null && managementTenantId.equals(item.getTenantId()));
            ordered.add(item);
        }
        ordered.sort((left, right) -> {
            int leftRank = tenantSortRank(left, managementTenantId, defaultTenantId);
            int rightRank = tenantSortRank(right, managementTenantId, defaultTenantId);
            if (leftRank != rightRank) {
                return Integer.compare(leftRank, rightRank);
            }
            Long leftId = left.getTenantId() != null ? left.getTenantId() : Long.MAX_VALUE;
            Long rightId = right.getTenantId() != null ? right.getTenantId() : Long.MAX_VALUE;
            return Long.compare(leftId, rightId);
        });
        return ordered;
    }

    private int tenantSortRank(AuthTenantOptionVO option, Long managementTenantId, Long defaultTenantId) {
        if (managementTenantId != null && managementTenantId.equals(option.getTenantId())) {
            return 0;
        }
        if (defaultTenantId != null && defaultTenantId.equals(option.getTenantId())) {
            return 1;
        }
        return 2;
    }

    private String resolveDefaultBusinessTenantCode(List<AuthTenantOptionVO> orderedTenants) {
        Long defaultTenantId = tenantConfigProperties.getDefaultTenantId();
        if (defaultTenantId != null) {
            for (AuthTenantOptionVO option : orderedTenants) {
                if (!option.isPlatform() && defaultTenantId.equals(option.getTenantId())) {
                    return option.getTenantCode();
                }
            }
        }
        for (AuthTenantOptionVO option : orderedTenants) {
            if (!option.isPlatform()) {
                return option.getTenantCode();
            }
        }
        return orderedTenants.get(0).getTenantCode();
    }

    private List<String> filterExposedPermissions(Set<String> raw, boolean platformAdmin, boolean inPlatformControlSpace) {
        if (raw == null || raw.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> filtered = new ArrayList<>(raw.size());
        for (String perm : raw) {
            if (!StringUtils.hasText(perm)) {
                continue;
            }
            String trimmed = perm.trim();
            if ("system:tenant:switch".equals(trimmed)) {
                if (platformAdmin) {
                    filtered.add(trimmed);
                }
                continue;
            }
            if (!inPlatformControlSpace && PlatformAccessService.isPlatformOnlyPermission(trimmed)) {
                continue;
            }
            filtered.add(trimmed);
        }
        return filtered;
    }

    private List<AuthMenuNodeVO> convertMenuTree(List<com.cloudflow.auth.domain.vo.SysMenuTreeVO> entities) {
        if (entities == null || entities.isEmpty()) {
            return Collections.emptyList();
        }
        List<AuthMenuNodeVO> nodes = new ArrayList<>(entities.size());
        for (com.cloudflow.auth.domain.vo.SysMenuTreeVO entity : entities) {
            AuthMenuNodeVO node = new AuthMenuNodeVO();
            node.setMenuId(entity.getMenuId());
            node.setParentId(entity.getParentId());
            node.setMenuName(entity.getMenuName());
            node.setOrderNum(entity.getOrderNum());
            node.setPath(entity.getPath());
            node.setComponent(entity.getComponent());
            node.setQuery(entity.getQuery());
            node.setMenuType(entity.getMenuType());
            node.setVisible(entity.getVisible());
            node.setStatus(entity.getStatus());
            node.setPerms(entity.getPerms());
            node.setIcon(entity.getIcon());
            node.setChildren(convertMenuTree(entity.getChildren()));
            nodes.add(node);
        }
        return nodes;
    }

    private String validateTenantAvailable(SysTenant tenant) {
        if (tenant == null) {
            return "企业租户不存在";
        }
        if (!"0".equals(tenant.getStatus())) {
            return "该企业租户已停用";
        }
        if (tenant.getExpireTime() != null && LocalDateTime.now().isAfter(tenant.getExpireTime())) {
            return "该企业租户服务已过期";
        }
        return null;
    }

    private String resolveRawToken(HttpServletRequest request) {
        String header = request.getHeader(AuthCookieSupport.AUTH_COOKIE_NAME);
        if (StringUtils.hasText(header)) {
            return AuthCookieSupport.unwrapBearerToken(header);
        }
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if (AuthCookieSupport.AUTH_COOKIE_NAME.equals(cookie.getName())
                        && StringUtils.hasText(cookie.getValue())) {
                    return AuthCookieSupport.unwrapBearerToken(cookie.getValue());
                }
            }
        }
        return null;
    }

    private List<String> extractStringList(Collection<String> primary, Collection<String> fallback) {
        if (primary != null && !primary.isEmpty()) {
            List<String> list = new ArrayList<>();
            for (String item : primary) {
                if (StringUtils.hasText(item)) {
                    list.add(item);
                }
            }
            if (!list.isEmpty()) {
                return list;
            }
        }
        return fallback != null ? new ArrayList<>(fallback) : Collections.emptyList();
    }

    private String maskAccount(SysUser user) {
        String email = trimValue(user.getEmail());
        int at = email.indexOf('@');
        if (at > 0 && at < email.length() - 1) {
            return email.substring(0, 1) + "***" + email.substring(at);
        }
        String username = trimValue(user.getUserName());
        return username.isEmpty() ? "" : username.substring(0, 1) + "***";
    }

    private String trimValue(String value) {
        return value == null ? "" : value.trim();
    }
}
