package com.cloudflow.auth.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaIgnore;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.auth.domain.LoginBody;
import com.cloudflow.auth.domain.RegisterBody;
import com.cloudflow.auth.domain.SysMenu;
import com.cloudflow.auth.domain.SysTenant;
import com.cloudflow.auth.domain.SysUser;
import com.cloudflow.auth.domain.dto.ChangePasswordDTO;
import com.cloudflow.auth.domain.dto.ProfileUpdateDTO;
import com.cloudflow.auth.domain.dto.SwitchTenantDTO;
import com.cloudflow.auth.domain.dto.TotpDisableDTO;
import com.cloudflow.auth.domain.dto.TotpEnableDTO;
import com.cloudflow.auth.domain.dto.TotpLoginDTO;
import com.cloudflow.auth.domain.dto.TotpSetupDTO;
import com.cloudflow.auth.domain.dto.UserInfo;
import com.cloudflow.auth.domain.vo.AuthInfoVO;
import com.cloudflow.auth.domain.vo.AuthMenuNodeVO;
import com.cloudflow.auth.domain.vo.AuthTenantOptionVO;
import com.cloudflow.auth.domain.vo.AuthUserProfileVO;
import com.cloudflow.auth.domain.vo.LoginTokenVO;
import com.cloudflow.auth.domain.vo.SwitchTenantVO;
import com.cloudflow.auth.domain.vo.TotpSetupVO;
import com.cloudflow.auth.domain.vo.TotpStatusVO;
import com.cloudflow.auth.mapper.AuthSessionMapper;
import com.cloudflow.auth.platform.PlatformAccessProperties;
import com.cloudflow.auth.platform.PlatformAccessService;
import com.cloudflow.auth.service.AuthSessionService;
import com.cloudflow.auth.service.CaptchaService;
import com.cloudflow.auth.service.ForcePasswordChangeService;
import com.cloudflow.auth.service.ILegalAgreementService;
import com.cloudflow.auth.service.ILoginLogService;
import com.cloudflow.auth.service.ISysMenuService;
import com.cloudflow.auth.service.ISysTenantService;
import com.cloudflow.auth.service.ISysUserBlacklistService;
import com.cloudflow.auth.service.ISysUserService;
import com.cloudflow.auth.service.LoginCompletionService;
import com.cloudflow.auth.service.LoginLockService;
import com.cloudflow.auth.service.PasswordPolicyService;
import com.cloudflow.auth.service.PasswordService;
import com.cloudflow.auth.service.TotpService;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ErrorCodeConstants;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.core.utils.IpUtils;
import com.cloudflow.common.idempotent.annotation.RepeatSubmit;
import com.cloudflow.common.ratelimiter.annotation.RateLimiter;
import com.cloudflow.common.ratelimiter.enums.LimitType;
import com.cloudflow.common.redis.core.SysConfigHelper;
import com.cloudflow.common.security.cookie.AuthCookieSupport;
import com.cloudflow.common.security.core.TokenService;
import com.cloudflow.common.security.service.CurrentPermissionService;
import com.cloudflow.common.tenant.TenantBroker;
import com.cloudflow.common.tenant.TenantConfigProperties;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.util.StringUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 认证、个人资料、TOTP 与多租户切换控制器（强类型 VO/DTO，100% XML 查询）。
 */
@RestController
@RequiredArgsConstructor
public class AuthController {

    private final TokenService tokenService;
    private final CurrentPermissionService currentPermissions;
    private final AuthSessionMapper authSessionMapper;
    private final AuthSessionService authSessionService;
    private final ISysMenuService sysMenuService;
    private final ISysUserService sysUserService;
    private final ISysTenantService sysTenantService;
    private final CaptchaService captchaService;
    private final LoginCompletionService loginCompletionService;
    private final TenantConfigProperties tenantConfigProperties;
    private final ILoginLogService loginLogService;
    private final LoginLockService loginLockService;
    private final ISysUserBlacklistService userBlacklistService;
    private final PasswordService passwordService;
    private final PasswordPolicyService passwordPolicyService;
    private final ForcePasswordChangeService forcePasswordChangeService;
    private final SysConfigHelper sysConfigHelper;
    private final ILegalAgreementService legalAgreementService;
    private final TotpService totpService;
    private final PlatformAccessProperties platformAccessProperties;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.cloudflow.auth.saas.service.FeatureFlagService featureFlagService;

    @PostMapping("/login")
    @SaIgnore
    @RepeatSubmit.Disabled
    @RateLimiter(key = "auth:login", time = 60, count = 10, limitType = LimitType.IP, message = "登录尝试过于频繁，请稍后再试")
    public R<LoginTokenVO> login(@RequestBody @Validated LoginBody form, HttpServletRequest request, HttpServletResponse response) {
        long startAt = System.currentTimeMillis();
        String username = trimValue(form.getUsername());

        if (!captchaService.validatePassToken(form.getCaptchaToken(), IpUtils.getIpAddr(request))) {
            loginLogService.recordLoginFailure(username, tenantConfigProperties.getDefaultTenantId(),
                    request, "验证码失效或错误，请重新验证", System.currentTimeMillis() - startAt);
            return R.fail("验证码失效或错误，请重新验证");
        }

        SysTenant tenant = resolveTenantByCode(form.getTenantCode());
        String tenantError = validateTenantAvailable(tenant, false);
        if (tenantError != null) {
            loginLogService.recordLoginFailure(username, tenantConfigProperties.getDefaultTenantId(),
                    request, tenantError, System.currentTimeMillis() - startAt);
            return R.fail(tenantError);
        }

        if (loginLockService.isLocked(username, tenant.getTenantId())) {
            loginLogService.recordLoginFailure(username, tenant.getTenantId(),
                    request, "账号已锁定", System.currentTimeMillis() - startAt);
            int lockMinutes = sysConfigHelper.getConfigInt("sys.user.login.lockTime", 15);
            return R.fail("登录失败次数过多，账号已锁定 " + lockMinutes + " 分钟，请稍后再试");
        }

        try {
            legalAgreementService.assertCurrentReleaseAccepted(tenant, form.getLegalReleaseCode());
        } catch (ServiceException ex) {
            loginLogService.recordLoginFailure(username, tenant.getTenantId(),
                    request, ex.getMessage(), System.currentTimeMillis() - startAt);
            return R.fail(ex.getMessage());
        }

        SysUser user = TenantBroker.applyWithoutTenant(
                ignored -> authSessionMapper.selectUserByUsernameAndTenant(username, tenant.getTenantId()));
        if (user == null || Integer.valueOf(1).equals(user.getDeleted()) || !"0".equals(user.getStatus())) {
            loginLogService.recordLoginFailure(username, tenant.getTenantId(),
                    request, "账号不存在或状态异常", System.currentTimeMillis() - startAt);
            return R.fail("用户名或密码错误");
        }

        if (!passwordService.matchesPassword(form.getPassword(), user.getPassword())) {
            loginLockService.recordFailure(username, user.getTenantId());
            loginLogService.recordLoginFailure(username, user.getTenantId(),
                    request, "密码错误", System.currentTimeMillis() - startAt);
            return R.fail("用户名或密码错误");
        }

        if (userBlacklistService.isBanned(user.getUserId())) {
            loginLogService.recordLoginFailure(username, user.getTenantId(),
                    request, "用户已被拉黑", System.currentTimeMillis() - startAt);
            return R.fail("账号已被限制登录,请联系管理员");
        }

        if (totpService.isEnabled(user.getUserId(), user.getTenantId())) {
            String tempToken = totpService.issueLoginChallenge(user, form.getLegalReleaseCode(), startAt);
            return R.ok(LoginTokenVO.builder()
                    .requiresTotp(true)
                    .tempToken(tempToken)
                    .userEmailMasked(maskAccount(user))
                    .build());
        }

        return loginCompletionService.completeLogin(user, tenant, form.getLegalReleaseCode(), request, response, startAt);
    }

    @PostMapping("/login/totp")
    @SaIgnore
    @RepeatSubmit.Disabled
    @RateLimiter(key = "auth:login:totp", time = 60, count = 10, limitType = LimitType.IP, message = "验证码尝试过于频繁，请稍后再试")
    public R<LoginTokenVO> verifyLoginTotp(
            @RequestBody @Validated TotpLoginDTO form,
            HttpServletRequest request,
            HttpServletResponse response) {
        TotpService.PendingLoginChallenge challenge = totpService.claimLoginChallenge(trimValue(form.getTempToken()));
        TotpService.LoginChallengePayload payload = challenge.payload();
        SysUser user = TenantBroker.applyWithoutTenant(
                ignored -> authSessionMapper.selectUserByIdAndTenant(payload.userId(), payload.tenantId()));
        SysTenant tenant = resolveTenantById(payload.tenantId());
        String tenantError = validateTenantAvailable(tenant, false);
        if (user == null || Integer.valueOf(1).equals(user.getDeleted()) || !"0".equals(user.getStatus()) || tenantError != null) {
            throw new ServiceException("账号状态已变更，请重新登录", ErrorCodeConstants.BAD_REQUEST);
        }
        if (userBlacklistService.isBanned(user.getUserId())) {
            throw new ServiceException("账号已被限制登录,请联系管理员", ErrorCodeConstants.FORBIDDEN);
        }
        if (!totpService.verifyLoginCode(user.getUserId(), user.getTenantId(), form.getCode())) {
            loginLockService.recordFailure(user.getUserName(), user.getTenantId());
            loginLogService.recordLoginFailure(user.getUserName(), user.getTenantId(),
                    request, "动态验证码错误", System.currentTimeMillis() - payload.startedAt());
            return R.fail("验证码错误，请重新登录后重试");
        }

        return loginCompletionService.completeLogin(user, tenant, payload.legalReleaseCode(), request, response, payload.startedAt());
    }

    @PostMapping("/register")
    @SaIgnore
    @RepeatSubmit.Disabled
    @RateLimiter(key = "auth:register", time = 60, count = 5, limitType = LimitType.IP, message = "注册请求过于频繁，请稍后再试")
    public R<String> register(@RequestBody @Validated RegisterBody registerBody, HttpServletRequest request) {
        if (!captchaService.validatePassToken(registerBody.getCaptchaToken(), IpUtils.getIpAddr(request))) {
            return R.fail("验证码失效或错误，请重新验证");
        }

        if (!registerBody.getPassword().equals(registerBody.getConfirmPassword())) {
            return R.fail("两次输入的密码不一致");
        }

        String username = trimValue(registerBody.getUsername());
        SysTenant tenant = resolveTenantByCode(registerBody.getTenantCode());
        String tenantError = validateTenantAvailable(tenant, true);
        if (tenantError != null) {
            return R.fail(tenantError);
        }
        if (platformAccessProperties.configured()
                && Objects.equals(platformAccessProperties.getManagementTenantId(), tenant.getTenantId())) {
            return R.fail("平台总控空间不支持自助注册");
        }

        try {
            legalAgreementService.assertCurrentReleaseAccepted(tenant, registerBody.getLegalReleaseCode());
        } catch (ServiceException ex) {
            return R.fail(ex.getMessage());
        }

        String emailDomainError = validateEmailDomainAllowed(tenant, registerBody.getEmail());
        if (emailDomainError != null) {
            return R.fail(emailDomainError);
        }

        long existingCount = TenantBroker.applyWithoutTenant(
                ignored -> authSessionMapper.countUserByUsernameAndTenant(username, tenant.getTenantId()));
        if (existingCount > 0L) {
            return R.fail("用户 '" + username + "' 已存在");
        }

        SysUser user = new SysUser();
        user.setUserName(username);
        user.setNickName(username);
        passwordPolicyService.validateOrThrow(registerBody.getPassword(), user);
        user.setPassword(registerBody.getPassword());
        user.setEmail(registerBody.getEmail());
        user.setStatus("0");
        user.setDeleted(0);
        user.setTenantId(tenant.getTenantId());

        try {
            sysUserService.insertUser(user);
            legalAgreementService.recordConsent(user, registerBody.getLegalReleaseCode(), request, "REGISTER");
        } catch (IllegalStateException ex) {
            return R.fail(ex.getMessage());
        }

        return R.ok("注册成功");
    }

    @GetMapping("/tenant/options")
    @SaIgnore
    @RateLimiter(key = "auth:tenant-options", time = 60, count = 120, limitType = LimitType.IP)
    public R<List<AuthTenantOptionVO>> tenantOptions() {
        List<AuthTenantOptionVO> tenants = TenantBroker.applyWithoutTenant(
                ignored -> authSessionMapper.selectActiveTenants(LocalDateTime.now()));
        return R.ok(enrichAndSortTenantOptions(tenants));
    }

    @GetMapping("/info")
    @SaCheckPermission("system:auth:info")
    public R<AuthInfoVO> info(HttpServletRequest request, HttpServletResponse response) {
        String rawToken = resolveRawToken(request);
        LoginSessionPrincipal principal = requireLoginUser(rawToken);
        Long userId = requireUserId(principal);
        Long tokenTenantId = principal.getTenantId();
        SysUser latestUser = TenantBroker.applyWithoutTenant(ignored -> authSessionMapper.selectUserById(userId));
        if (latestUser == null || !Objects.equals(latestUser.getUserId(), userId)
                || latestUser.getTenantId() == null || tokenTenantId == null
                || !"0".equals(latestUser.getStatus()) || !Integer.valueOf(0).equals(latestUser.getDeleted())) {
            throw new ServiceException("用户信息不存在", ErrorCodeConstants.UNAUTHORIZED);
        }

        UserInfo userInfo = TenantBroker.applyAs(latestUser.getTenantId(), accountTenantId ->
                sysUserService.findUserInfo(latestUser.getUserName(), accountTenantId));
        if (userInfo == null || userInfo.getSysUser() == null
                || !Objects.equals(userInfo.getSysUser().getUserId(), userId)
                || !Objects.equals(userInfo.getSysUser().getTenantId(), latestUser.getTenantId())) {
            throw new ServiceException("用户信息不存在", ErrorCodeConstants.UNAUTHORIZED);
        }
        boolean platformAdmin = platformAccessProperties.permits(userId, latestUser.getTenantId());
        if (!Objects.equals(tokenTenantId, latestUser.getTenantId()) && !platformAdmin) {
            throw new ServiceException("仅平台总管理员可切换企业租户", ErrorCodeConstants.FORBIDDEN);
        }
        boolean forcePasswordChange = forcePasswordChangeService.isRequired(latestUser);
        Long tenantId = principal.getTenantId() != null ? principal.getTenantId() : latestUser.getTenantId();
        Long deptId = resolveDeptId(principal, latestUser);
        SysTenant activeTenant = resolveTenantById(tenantId);
        boolean impersonatingTenant = platformAdmin && !Objects.equals(tenantId, latestUser.getTenantId());
        SysTenant platformTenant = impersonatingTenant ? resolveTenantById(latestUser.getTenantId()) : null;

        String avatar = latestUser.getAvatar();
        if (avatar == null) {
            String avatarApi = sysConfigHelper.getConfigValue("sys.auth.avatar.apiUrl",
                    "https://api.dicebear.com/7.x/avataaars/svg");
            avatar = avatarApi + "?seed=" + latestUser.getUserName();
        }
        List<String> roles = new ArrayList<>(resolveStringCollection(principal.getRoleKeys(), userInfo.getRoles()));
        boolean inPlatformControlSpace = platformAccessProperties.permits(userId, tenantId);
        List<String> permissions = filterExposedPermissions(
                currentPermissions.internalPermissions(userId, tenantId,
                        resolveStringCollection(principal.getPermissions(), userInfo.getPermissions())),
                platformAdmin,
                inPlatformControlSpace);
        String resolvedRole = !roles.isEmpty() ? roles.get(0).toUpperCase(Locale.ROOT) : "USER";

        AuthUserProfileVO profile = new AuthUserProfileVO();
        profile.setUserId(latestUser.getUserId());
        profile.setUserName(latestUser.getUserName());
        profile.setNickName(latestUser.getNickName());
        profile.setEmail(latestUser.getEmail());
        profile.setPhone(latestUser.getPhonenumber());
        profile.setStatus(latestUser.getStatus());
        profile.setCreateTime(latestUser.getCreateTime());
        profile.setAvatar(avatar);
        profile.setTenantId(tenantId);
        profile.setOwnerTenantId(latestUser.getTenantId());
        profile.setPlatformAdmin(platformAdmin);
        profile.setImpersonatingTenant(impersonatingTenant);
        profile.setPlatformTenantId(platformAdmin ? latestUser.getTenantId() : null);
        profile.setPlatformTenantName(platformTenant != null ? platformTenant.getTenantName()
                : (platformAdmin && activeTenant != null ? activeTenant.getTenantName() : null));
        profile.setDeptId(deptId);
        if (deptId != null) {
            profile.setDeptName(TenantBroker.applyWithoutTenant(
                    ignored -> authSessionMapper.selectDeptNameById(deptId, tenantId)));
        }
        if (activeTenant != null) {
            profile.setTenantCode(activeTenant.getTenantCode());
            profile.setTenantName(activeTenant.getTenantName());
        } else {
            profile.setTenantName(principal.getTenantName());
        }
        profile.setRole(resolvedRole);
        profile.setForcePasswordChange(forcePasswordChange);

        AuthCookieSupport.addAuthCookies(request, response, rawToken, tokenService.getExpirationSeconds());

        return R.ok(AuthInfoVO.builder()
                .user(profile)
                .roles(roles)
                .permissions(permissions)
                .enabledFeatureFlags(featureFlagService == null ? List.of() : featureFlagService.listEnabledFlagsForTenant(tenantId))
                .forcePasswordChange(forcePasswordChange)
                .build());
    }

    @PutMapping("/profile")
    @SaCheckPermission("system:user:profile:edit")
    public R<String> updateProfile(@RequestBody ProfileUpdateDTO dto, HttpServletRequest request) {
        LoginSessionPrincipal principal = requireLoginUser(request);
        Long userId = requireUserId(principal);

        String nickName = trimValue(dto.getNickName());
        if (!StringUtils.hasText(nickName)) {
            throw new ServiceException("显示名称不能为空", ErrorCodeConstants.BAD_REQUEST);
        }

        SysUser existing = requireExistingUser(userId);
        String phone = trimValue(dto.getPhonenumber());
        String resolvedPhone = StringUtils.hasText(phone) ? phone : trimValue(dto.getPhone());
        sysUserService.updateUserProfile(userId, nickName, trimValue(dto.getEmail()), resolvedPhone);
        sysUserService.evictUserInfoCache(existing.getUserName(), existing.getTenantId());
        return R.ok("保存成功");
    }

    @PutMapping("/profile/password")
    @SaCheckPermission("system:user:profile:password")
    public R<String> changeProfilePassword(@RequestBody ChangePasswordDTO dto, HttpServletRequest request) {
        LoginSessionPrincipal principal = requireLoginUser(request);
        Long userId = requireUserId(principal);

        String oldPassword = trimValue(dto.getOldPassword());
        String newPassword = trimValue(dto.getNewPassword());
        if (!StringUtils.hasText(oldPassword) || !StringUtils.hasText(newPassword)) {
            throw new ServiceException("密码不能为空", ErrorCodeConstants.BAD_REQUEST);
        }
        if (oldPassword.equals(newPassword)) {
            throw new ServiceException("新密码不能与当前密码相同", ErrorCodeConstants.BAD_REQUEST);
        }

        SysUser existing = requireExistingUser(userId);
        if (!passwordService.matchesPassword(oldPassword, existing.getPassword())) {
            throw new ServiceException("当前密码错误", ErrorCodeConstants.BAD_REQUEST);
        }
        passwordPolicyService.validateOrThrow(newPassword, existing);
        sysUserService.changePasswordDirect(userId, passwordService.encodePassword(newPassword),
                ForcePasswordChangeService.NOT_REQUIRED);
        sysUserService.evictUserInfoCache(existing.getUserName(), existing.getTenantId());
        return R.ok("密码修改成功");
    }

    @GetMapping("/profile/totp/status")
    @SaCheckPermission("system:user:profile:password")
    public R<TotpStatusVO> getTotpStatus(HttpServletRequest request) {
        LoginSessionPrincipal principal = requireLoginUser(request);
        SysUser user = requireExistingUser(requireUserId(principal));
        return R.ok(totpService.getStatus(user.getUserId(), user.getTenantId()));
    }

    @PostMapping("/profile/totp/setup")
    @RepeatSubmit.Disabled
    @SaCheckPermission("system:user:profile:password")
    @RateLimiter(key = "auth:profile:totp:setup", time = 60, count = 5, limitType = LimitType.USER)
    public R<TotpSetupVO> setupTotp(@RequestBody @Validated TotpSetupDTO dto, HttpServletRequest request) {
        LoginSessionPrincipal principal = requireLoginUser(request);
        SysUser user = requireExistingUser(requireUserId(principal));
        verifyCurrentPassword(user, dto.getPassword());
        return R.ok(totpService.beginSetup(user));
    }

    @PostMapping("/profile/totp/enable")
    @RepeatSubmit.Disabled
    @SaCheckPermission("system:user:profile:password")
    @RateLimiter(key = "auth:profile:totp:enable", time = 60, count = 10, limitType = LimitType.USER)
    public R<TotpStatusVO> enableTotp(@RequestBody @Validated TotpEnableDTO dto, HttpServletRequest request) {
        LoginSessionPrincipal principal = requireLoginUser(request);
        SysUser user = requireExistingUser(requireUserId(principal));
        verifyCurrentPassword(user, dto.getPassword());
        LocalDateTime enabledAt = totpService.enable(user, dto.getCode());
        return R.ok(new TotpStatusVO(true, true, enabledAt));
    }

    @PostMapping("/profile/totp/disable")
    @RepeatSubmit.Disabled
    @SaCheckPermission("system:user:profile:password")
    @RateLimiter(key = "auth:profile:totp:disable", time = 60, count = 5, limitType = LimitType.USER)
    public R<TotpStatusVO> disableTotp(@RequestBody @Validated TotpDisableDTO dto, HttpServletRequest request) {
        LoginSessionPrincipal principal = requireLoginUser(request);
        SysUser user = requireExistingUser(requireUserId(principal));
        verifyCurrentPassword(user, dto.getPassword());
        totpService.disable(user);
        return R.ok(new TotpStatusVO(true, false, null));
    }

    @GetMapping("/getRouters")
    @SaCheckPermission("system:auth:router")
    public R<List<AuthMenuNodeVO>> getRouters(HttpServletRequest request) {
        LoginSessionPrincipal principal = requireLoginUser(request);
        Long userId = requireUserId(principal);
        List<com.cloudflow.auth.domain.vo.SysMenuTreeVO> menus = TenantBroker.applyWithoutTenant(ignored ->
                sysMenuService.selectMenuTreeByUserId(userId));
        return R.ok(convertMenuTree(menus));
    }

    @PostMapping("/logout")
    @RepeatSubmit.Disabled
    @SaCheckPermission("system:auth:logout")
    @RateLimiter(key = "auth:logout", time = 60, count = 30, limitType = LimitType.IP)
    public R<String> logout(HttpServletRequest request, HttpServletResponse response) {
        authSessionService.logout(request, response);
        return R.ok("退出成功");
    }

    @PostMapping("/switchTenant")
    @RepeatSubmit.Disabled
    @Audit(name = "平台总管跨租户切换", highRisk = true)
    @SaCheckPermission("system:tenant:switch")
    @RateLimiter(key = "auth:switch-tenant", time = 60, count = 20, limitType = LimitType.USER)
    public R<SwitchTenantVO> switchTenant(@RequestBody SwitchTenantDTO dto, HttpServletRequest request, HttpServletResponse response) {
        String rawToken = resolveRawToken(request);
        LoginSessionPrincipal principal = requireTenantSwitchUser(request);
        Long targetTenantId = dto.getTenantId();
        if (targetTenantId == null) {
            throw new ServiceException("租户ID不能为空", ErrorCodeConstants.BAD_REQUEST);
        }
        SysTenant targetTenant = resolveTenantById(targetTenantId);
        String tenantError = validateTenantAvailable(targetTenant, false);
        if (tenantError != null) {
            throw new ServiceException(tenantError, ErrorCodeConstants.BAD_REQUEST);
        }

        principal.setTenantId(targetTenant.getTenantId());
        principal.setTenantCode(targetTenant.getTenantCode());
        principal.setTenantName(targetTenant.getTenantName());
        principal.setDataScope(0);
        principal.setDsDeptIds(new ArrayList<>());
        principal.setDeptId(null);
        principal.setDeptName(null);

        if (StringUtils.hasText(rawToken)) {
            tokenService.deleteToken(rawToken);
        }
        String newToken = tokenService.createToken(principal);
        AuthCookieSupport.addAuthCookies(request, response, newToken, tokenService.getExpirationSeconds());

        return R.ok(SwitchTenantVO.builder()
                .token(newToken)
                .tenantId(targetTenant.getTenantId())
                .tenantCode(targetTenant.getTenantCode())
                .message("租户切换成功")
                .build());
    }

    @GetMapping("/tenant/switch-options")
    @SaCheckPermission("system:tenant:switch")
    @RateLimiter(key = "auth:tenant-switch-options", time = 60, count = 60, limitType = LimitType.USER)
    public R<PageResult<AuthTenantOptionVO>> tenantSwitchOptions(
            @RequestParam(defaultValue = "1") int pageNum,
            @RequestParam(defaultValue = "20") int pageSize,
            @RequestParam(defaultValue = "") String keyword,
            HttpServletRequest request) {
        requireTenantSwitchUser(request);
        String search = keyword == null ? "" : keyword.trim();
        if (pageNum < 1 || pageNum > 1000000 || pageSize < 1 || pageSize > 50 || search.length() > 50) {
            throw new ServiceException("租户查询参数无效", ErrorCodeConstants.BAD_REQUEST);
        }
        Page<AuthTenantOptionVO> page = TenantBroker.applyWithoutTenant(ignored ->
                authSessionMapper.selectSwitchTenantPage(new Page<>(pageNum, pageSize), LocalDateTime.now(), search));
        List<AuthTenantOptionVO> records = enrichAndSortTenantOptions(page.getRecords());
        return R.ok(PageResult.of(records, page.getTotal(), (int) page.getCurrent(), (int) page.getSize()));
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

    private void verifyCurrentPassword(SysUser user, String password) {
        if (!StringUtils.hasText(password)
                || !passwordService.matchesPassword(password, user.getPassword())) {
            throw new ServiceException("当前密码错误", ErrorCodeConstants.BAD_REQUEST);
        }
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

    private LoginSessionPrincipal requireLoginUser(HttpServletRequest request) {
        return requireLoginUser(resolveRawToken(request));
    }

    private LoginSessionPrincipal requireLoginUser(String rawToken) {
        LoginSessionPrincipal principal = tokenService.verifyToken(rawToken);
        if (principal == null) {
            throw new ServiceException("Token已过期或无效", ErrorCodeConstants.UNAUTHORIZED);
        }
        return principal;
    }

    private Long requireUserId(LoginSessionPrincipal principal) {
        Long userId = principal.getUserId();
        if (userId == null) {
            throw new ServiceException("登录用户信息异常", ErrorCodeConstants.UNAUTHORIZED);
        }
        return userId;
    }

    private SysUser requireExistingUser(Long userId) {
        SysUser existing = TenantBroker.applyWithoutTenant(ignored -> authSessionMapper.selectUserById(userId));
        if (existing == null) {
            throw new ServiceException("用户不存在", ErrorCodeConstants.NOT_FOUND);
        }
        return existing;
    }

    private String resolveRawToken(HttpServletRequest request) {
        return AuthCookieSupport.resolveRawToken(request);
    }

    private String trimValue(Object value) {
        return value == null ? "" : String.valueOf(value).trim();
    }

    private SysTenant resolveTenantByCode(String tenantCode) {
        String normalizedCode = trimValue(tenantCode);
        if (!StringUtils.hasText(normalizedCode)) {
            return null;
        }
        return TenantBroker.applyWithoutTenant(ignored -> authSessionMapper.selectTenantByCode(normalizedCode));
    }

    private SysTenant resolveTenantById(Long tenantId) {
        if (tenantId == null) {
            return null;
        }
        return TenantBroker.applyWithoutTenant(ignored -> authSessionMapper.selectTenantById(tenantId));
    }

    private String validateTenantAvailable(SysTenant tenant, boolean checkUserLimit) {
        if (tenant == null) {
            return "租户不存在";
        }
        if (!"0".equals(tenant.getStatus())) {
            return "租户已停用";
        }
        if (tenant.getExpireTime() != null && LocalDateTime.now().isAfter(tenant.getExpireTime())) {
            return "租户已过期";
        }
        if (checkUserLimit && sysTenantService.isUserLimitReached(tenant.getTenantId())) {
            return "租户用户数量已达上限";
        }
        return null;
    }

    private String validateEmailDomainAllowed(SysTenant tenant, String email) {
        if (tenant == null) {
            return null;
        }
        String allowedDomainsConfig = tenant.getAllowedEmailDomains();
        if (!StringUtils.hasText(allowedDomainsConfig)) {
            return null;
        }
        if (!StringUtils.hasText(email)) {
            return "当前租户限制注册邮箱域名，邮箱不能为空";
        }
        int atIndex = email.lastIndexOf('@');
        if (atIndex < 0 || atIndex == email.length() - 1) {
            return "邮箱格式不正确";
        }
        String domain = email.substring(atIndex + 1).trim().toLowerCase(Locale.ROOT);
        if (domain.isEmpty()) {
            return "邮箱格式不正确";
        }
        Set<String> allowedDomains = Arrays.stream(allowedDomainsConfig.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(value -> value.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        if (allowedDomains.isEmpty()) {
            return null;
        }
        if (!allowedDomains.contains(domain)) {
            return "当前租户不允许使用该邮箱域名注册";
        }
        return null;
    }

    private Long resolveDeptId(LoginSessionPrincipal principal, SysUser cachedUser) {
        if (principal.getDeptId() != null) {
            return principal.getDeptId();
        }
        return Objects.equals(principal.getTenantId(), cachedUser.getTenantId())
                ? cachedUser.getDeptId() : null;
    }

    private Collection<String> resolveStringCollection(Collection<String> tokenValue, Collection<String> fallback) {
        if (tokenValue != null && !tokenValue.isEmpty()) {
            List<String> values = new ArrayList<>();
            for (String item : tokenValue) {
                if (StringUtils.hasText(item)) {
                    values.add(item);
                }
            }
            if (!values.isEmpty()) {
                return values;
            }
        }
        return fallback == null ? Collections.emptyList() : fallback;
    }

    private LoginSessionPrincipal requireTenantSwitchUser(HttpServletRequest request) {
        LoginSessionPrincipal principal = requireLoginUser(request);
        Long userId = requireUserId(principal);
        SysUser account = TenantBroker.applyWithoutTenant(ignored -> authSessionMapper.selectUserById(userId));
        if (account == null || !Objects.equals(userId, account.getUserId()) || account.getTenantId() == null
                || !"0".equals(account.getStatus()) || !Integer.valueOf(0).equals(account.getDeleted())) {
            throw new ServiceException("用户信息不存在", ErrorCodeConstants.UNAUTHORIZED);
        }
        if (!platformAccessProperties.permits(userId, account.getTenantId())) {
            throw new ServiceException("仅平台总管理员可切换企业租户", ErrorCodeConstants.FORBIDDEN);
        }
        if (!hasAdminRole(principal.getRoleKeys())) {
            throw new ServiceException("仅平台总管理员可切换企业租户", ErrorCodeConstants.FORBIDDEN);
        }
        UserInfo current = TenantBroker.applyAs(account.getTenantId(),
                tenantId -> sysUserService.findUserInfo(account.getUserName(), tenantId));
        if (current == null || current.getSysUser() == null || !Objects.equals(current.getSysUser().getUserId(), userId)
                || !Objects.equals(current.getSysUser().getTenantId(), account.getTenantId()) || !hasAdminRole(current.getRoles())) {
            throw new ServiceException("当前账号已无租户切换资格", ErrorCodeConstants.FORBIDDEN);
        }
        LoginSessionPrincipal copy = principal.copy();
        copy.setOwnerTenantId(account.getTenantId());
        return copy;
    }

    private List<AuthTenantOptionVO> enrichAndSortTenantOptions(List<AuthTenantOptionVO> source) {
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
            int leftRank = tenantOptionRank(left, managementTenantId, defaultTenantId);
            int rightRank = tenantOptionRank(right, managementTenantId, defaultTenantId);
            if (leftRank != rightRank) {
                return Integer.compare(leftRank, rightRank);
            }
            Long leftId = left.getTenantId() != null ? left.getTenantId() : Long.MAX_VALUE;
            Long rightId = right.getTenantId() != null ? right.getTenantId() : Long.MAX_VALUE;
            return Long.compare(leftId, rightId);
        });
        return ordered;
    }

    private int tenantOptionRank(AuthTenantOptionVO option, Long managementTenantId, Long defaultTenantId) {
        if (managementTenantId != null && managementTenantId.equals(option.getTenantId())) {
            return 0;
        }
        if (defaultTenantId != null && defaultTenantId.equals(option.getTenantId())) {
            return 1;
        }
        return 2;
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

    private boolean hasAdminRole(Collection<String> roles) {
        if (roles == null) {
            return false;
        }
        for (String role : roles) {
            if (role != null && ("ADMIN".equalsIgnoreCase(role) || "PLATFORM_ADMIN".equalsIgnoreCase(role))) {
                return true;
            }
        }
        return false;
    }
}
