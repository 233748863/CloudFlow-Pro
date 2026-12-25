package com.cloudflow.common.security.core;

import cn.dev33.satoken.session.SaSession;
import cn.dev33.satoken.stp.StpUtil;
import cn.dev33.satoken.stp.parameter.SaLoginParameter;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.core.permission.LoginSessionPolicy;
import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.redis.config.SysConfigKeys;
import com.cloudflow.common.redis.core.SysConfigHelper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;

/**
 * 强类型 Token 会话服务。
 *
 * 统一通过 {@link LoginSessionPrincipal} 读写 Sa-Token Redis 会话，不再使用弱类型 Map。
 */
@Component
public class TokenService {

    public static final String LOGIN_USER_SESSION_KEY = LoginSessionPrincipal.SESSION_KEY;

    private static final long MILLIS_SECOND = 1000L;
    private static final long SECONDS_PER_MINUTE = 60L;
    private static final int DEFAULT_TOKEN_EXPIRATION_MINUTES = 30;
    private static final int DEFAULT_TOKEN_REFRESH_TIME_MINUTES = 20;

    @Autowired(required = false)
    private SysConfigHelper sysConfigHelper;

    @Autowired(required = false)
    private LoginSessionPolicy loginSessionPolicy;

    public TokenService() {
    }

    public TokenService(LoginSessionPolicy loginSessionPolicy) {
        this.loginSessionPolicy = loginSessionPolicy;
    }

    private int getExpiration() {
        if (sysConfigHelper != null) {
            return sysConfigHelper.getGlobalInt(SysConfigKeys.SECURITY_TOKEN_EXPIRATION,
                    DEFAULT_TOKEN_EXPIRATION_MINUTES);
        }
        return DEFAULT_TOKEN_EXPIRATION_MINUTES;
    }

    private int getRefreshTime() {
        if (sysConfigHelper != null) {
            return sysConfigHelper.getGlobalInt(SysConfigKeys.SECURITY_TOKEN_REFRESH_TIME,
                    DEFAULT_TOKEN_REFRESH_TIME_MINUTES);
        }
        return DEFAULT_TOKEN_REFRESH_TIME_MINUTES;
    }

    public long getExpirationSeconds() {
        return getExpiration() * SECONDS_PER_MINUTE;
    }

    public String createToken(LoginSessionPrincipal principal) {
        return createToken(principal, false);
    }

    public String createDetachedToken(LoginSessionPrincipal principal) {
        return createToken(principal, true);
    }

    private String createToken(LoginSessionPrincipal principal, boolean detached) {
        if (principal == null) {
            throw new IllegalArgumentException("登录用户信息不能为空");
        }
        Long userId = principal.getUserId();
        if (userId == null) {
            throw new IllegalArgumentException("登录用户缺少 userId");
        }
        if (!currentSession(principal)) {
            throw new ServiceException("账号或组织信息已变化，请重新登录", 401);
        }

        long timeoutSeconds = getExpirationSeconds();

        SaLoginParameter loginParameter = new SaLoginParameter()
                .setTimeout(timeoutSeconds)
                .setIsConcurrent(false)
                .setIsShare(false);

        String token;
        if (detached) {
            token = StpUtil.getStpLogic().createLoginSession(userId, loginParameter);
        } else {
            StpUtil.login(userId, loginParameter);
            token = StpUtil.getTokenValue();
        }

        long now = System.currentTimeMillis();
        LoginSessionPrincipal sessionUser = principal.copy();
        sessionUser.setUserId(userId);
        sessionUser.setToken(token);
        sessionUser.setLoginTime(now);
        sessionUser.setExpireTime(now + timeoutSeconds * MILLIS_SECOND);

        try {
            if (detached) {
                StpUtil.getSessionByLoginId(userId).set(LOGIN_USER_SESSION_KEY, sessionUser);
            } else {
                StpUtil.getSession().set(LOGIN_USER_SESSION_KEY, sessionUser);
            }
        } catch (RuntimeException failure) {
            if (detached) {
                deleteToken(token);
            }
            throw failure;
        }
        return token;
    }

    /**
     * 校验 Token 是否有效，并在接近过期时自动续期。
     */
    public LoginSessionPrincipal verifyToken(String token) {
        String rawToken = normalizeToken(token);
        if (!StringUtils.hasText(rawToken)) {
            return null;
        }

        try {
            Object loginId = StpUtil.getLoginIdByToken(rawToken);
            if (loginId == null) {
                return null;
            }

            long remainingSeconds = StpUtil.getTokenTimeout(rawToken);
            if (remainingSeconds == -2L) {
                return null;
            }

            LoginSessionPrincipal loginUser = getLoginUserByLoginId(loginId);
            if (loginUser == null) {
                return null;
            }

            long refreshThresholdSeconds = getRefreshTime() * SECONDS_PER_MINUTE;
            if (remainingSeconds > 0 && remainingSeconds <= refreshThresholdSeconds) {
                StpUtil.renewTimeout(rawToken, getExpiration() * SECONDS_PER_MINUTE);
                remainingSeconds = StpUtil.getTokenTimeout(rawToken);
            }

            loginUser.setToken(rawToken);
            if (remainingSeconds >= 0) {
                loginUser.setExpireTime(System.currentTimeMillis() + remainingSeconds * MILLIS_SECOND);
            }
            return loginUser;
        } catch (Exception ignored) {
            return null;
        }
    }

    /**
     * 按登录 ID 获取强类型登录会话主体。
     */
    public LoginSessionPrincipal getLoginUserByLoginId(Object loginId) {
        if (loginId == null) {
            return null;
        }

        SaSession session = StpUtil.getSessionByLoginId(loginId, false);
        if (session == null) {
            return null;
        }

        Object stored = session.get(LOGIN_USER_SESSION_KEY);
        if (!(stored instanceof LoginSessionPrincipal principal)) {
            return null;
        }

        LoginSessionPrincipal copy = principal.copy();
        return currentSession(copy) ? copy : null;
    }

    /**
     * 按 Token 获取强类型登录会话主体。
     */
    public LoginSessionPrincipal getLoginUserByToken(String token) {
        String rawToken = normalizeToken(token);
        if (!StringUtils.hasText(rawToken)) {
            return null;
        }

        try {
            Object loginId = StpUtil.getLoginIdByToken(rawToken);
            if (loginId == null) {
                return null;
            }
            LoginSessionPrincipal loginUser = getLoginUserByLoginId(loginId);
            if (loginUser == null) {
                return null;
            }
            loginUser.setToken(rawToken);
            return loginUser;
        } catch (Exception ignored) {
            return null;
        }
    }

    public long getTokenTimeout(String token) {
        String rawToken = normalizeToken(token);
        if (!StringUtils.hasText(rawToken)) {
            return -2L;
        }
        try {
            return StpUtil.getTokenTimeout(rawToken);
        } catch (Exception ignored) {
            return -2L;
        }
    }

    public long renewToken(String token) {
        String rawToken = normalizeToken(token);
        if (!StringUtils.hasText(rawToken)) {
            return -2L;
        }
        try {
            Object loginId = StpUtil.getLoginIdByToken(rawToken);
            if (loginId == null || getLoginUserByLoginId(loginId) == null) {
                return -2L;
            }
            long timeoutSeconds = getExpiration() * SECONDS_PER_MINUTE;
            StpUtil.renewTimeout(rawToken, timeoutSeconds);
            return StpUtil.getTokenTimeout(rawToken);
        } catch (Exception ignored) {
            return -2L;
        }
    }

    public List<String> searchTokenValue(String keyword, int start, int size, boolean sortType) {
        return StpUtil.searchTokenValue(keyword, start, size, sortType);
    }

    public List<String> getTokenValueListByLoginId(Object loginId) {
        if (loginId == null) {
            return List.of();
        }
        return StpUtil.getTokenValueListByLoginId(loginId);
    }

    public String getCurrentTokenValue() {
        try {
            return normalizeToken(StpUtil.getTokenValue());
        } catch (Exception ignored) {
            return null;
        }
    }

    public void deleteToken(String token) {
        String rawToken = normalizeToken(token);
        if (!StringUtils.hasText(rawToken)) {
            return;
        }
        StpUtil.logoutByTokenValue(rawToken);
    }

    public String normalizeToken(String token) {
        if (!StringUtils.hasText(token)) {
            return token;
        }
        return token.startsWith("Bearer ") ? token.substring(7) : token;
    }

    private boolean currentSession(LoginSessionPrincipal principal) {
        if (loginSessionPolicy == null) {
            return true;
        }
        try {
            Long ownerTenantId = principal.getOwnerTenantId();
            Long tenantId = principal.getTenantId();
            Long userId = principal.getUserId();
            Long userVersion = principal.getUserVersion();
            if (ownerTenantId == null || ownerTenantId <= 0L
                    || tenantId == null || tenantId <= 0L
                    || userId == null || userId <= 0L
                    || userVersion == null || userVersion < 0L || userVersion > Integer.MAX_VALUE) {
                return false;
            }
            return loginSessionPolicy.accepts(ownerTenantId, tenantId, userId, userVersion.intValue());
        } catch (RuntimeException unavailable) {
            return false;
        }
    }
}
