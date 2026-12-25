package com.cloudflow.auth.service.impl;

import com.cloudflow.auth.domain.dto.OnlineUserDTO;
import com.cloudflow.auth.domain.dto.OnlineUserQuery;
import com.cloudflow.auth.service.IOnlineUserService;
import com.cloudflow.auth.service.UserDataScopeService;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.security.LoginSessionPrincipal;
import com.cloudflow.common.core.utils.SecurityUtils;
import com.cloudflow.common.security.core.TokenService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 在线用户服务实现（绝不向前端暴露明文 Token，仅暴露 SHA-256 会话指纹）。
 */
@Service
@RequiredArgsConstructor
public class OnlineUserServiceImpl implements IOnlineUserService {

    private static final long MILLIS_SECOND = 1000L;

    private final TokenService tokenService;
    private final UserDataScopeService userDataScopeService;

    @Override
    public PageResult<OnlineUserDTO> selectOnlineUserPage(OnlineUserQuery query, PageQuery pageQuery) {
        PageQuery actualPageQuery = pageQuery != null ? pageQuery : new PageQuery();
        String currentToken = tokenService.normalizeToken(tokenService.getCurrentTokenValue());
        boolean isAdmin = SecurityUtils.isAdmin();
        Long currentTenantId = SecurityUtils.getTenantId();

        Set<String> tokenValues = collectActiveTokens(currentToken);
        if (CollectionUtils.isEmpty(tokenValues)) {
            return new PageResult<>(List.of(), 0L,
                    normalizePageNum(actualPageQuery.getPageNum()),
                    normalizePageSize(actualPageQuery.getPageSize()));
        }

        List<OnlineUserDTO> filteredUsers = tokenValues.stream()
                .map(token -> buildOnlineUser(token, currentToken))
                .filter(Objects::nonNull)
                .filter(user -> canAccess(user, isAdmin, currentTenantId))
                .filter(user -> matchQuery(user, query))
                .sorted(Comparator.comparing(OnlineUserDTO::getLoginTime,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());

        long total = filteredUsers.size();
        int pageNum = normalizePageNum(actualPageQuery.getPageNum());
        int pageSize = normalizePageSize(actualPageQuery.getPageSize());
        int fromIndex = Math.min((pageNum - 1) * pageSize, filteredUsers.size());
        int toIndex = Math.min(fromIndex + pageSize, filteredUsers.size());

        return new PageResult<>(new ArrayList<>(filteredUsers.subList(fromIndex, toIndex)), total, pageNum, pageSize);
    }

    @Override
    public int forceLogout(List<String> sessionIds) {
        if (CollectionUtils.isEmpty(sessionIds)) {
            return 0;
        }

        String currentToken = tokenService.normalizeToken(tokenService.getCurrentTokenValue());
        String currentSessionId = StringUtils.hasText(currentToken) ? sha256Hex(currentToken) : null;
        boolean isAdmin = SecurityUtils.isAdmin();
        Long currentTenantId = SecurityUtils.getTenantId();

        Set<String> targetSessionIds = sessionIds.stream()
                .filter(StringUtils::hasText)
                .map(String::trim)
                .filter(id -> !Objects.equals(id, currentSessionId))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (targetSessionIds.isEmpty()) {
            return 0;
        }

        Set<String> activeTokens = collectActiveTokens(currentToken);
        int successCount = 0;
        for (String token : activeTokens) {
            String rawToken = tokenService.normalizeToken(token);
            if (!StringUtils.hasText(rawToken) || Objects.equals(rawToken, currentToken)) {
                continue;
            }
            String sessionId = sha256Hex(rawToken);
            if (!targetSessionIds.contains(sessionId)) {
                continue;
            }
            OnlineUserDTO onlineUser = buildOnlineUser(rawToken, currentToken);
            if (onlineUser == null || !canAccess(onlineUser, isAdmin, currentTenantId)) {
                continue;
            }
            clearDataScopeSnapshot(onlineUser);
            tokenService.deleteToken(rawToken);
            successCount++;
        }
        return successCount;
    }

    private Set<String> collectActiveTokens(String currentToken) {
        LinkedHashSet<String> tokenValues = new LinkedHashSet<>();
        List<String> searchedTokens = tokenService.searchTokenValue("", 0, -1, false);
        if (!CollectionUtils.isEmpty(searchedTokens)) {
            for (String token : searchedTokens) {
                String normalized = tokenService.normalizeToken(token);
                if (StringUtils.hasText(normalized)) {
                    tokenValues.add(normalized);
                }
            }
        }
        if (StringUtils.hasText(currentToken)) {
            tokenValues.add(currentToken);
        }
        return tokenValues;
    }

    private void clearDataScopeSnapshot(OnlineUserDTO onlineUser) {
        if (onlineUser == null || onlineUser.getTenantId() == null || onlineUser.getUserId() == null) {
            return;
        }
        userDataScopeService.clear(onlineUser.getTenantId(), onlineUser.getUserId());
    }

    private OnlineUserDTO buildOnlineUser(String token, String currentToken) {
        String rawToken = tokenService.normalizeToken(token);
        if (!StringUtils.hasText(rawToken)) {
            return null;
        }

        LoginSessionPrincipal principal = tokenService.getLoginUserByToken(rawToken);
        if (principal == null) {
            return null;
        }

        long remainingSeconds = tokenService.getTokenTimeout(rawToken);
        if (remainingSeconds == -2L) {
            return null;
        }

        OnlineUserDTO onlineUser = new OnlineUserDTO();
        onlineUser.setSessionId(sha256Hex(rawToken));
        onlineUser.setTokenMask(maskToken(rawToken));
        onlineUser.setUserId(principal.getUserId());
        onlineUser.setUsername(principal.getUsername());
        onlineUser.setNickName(principal.getNickName());
        onlineUser.setDeptId(principal.getDeptId());
        onlineUser.setDeptName(principal.getDeptName());
        onlineUser.setTenantId(principal.getTenantId());
        onlineUser.setAvatar(principal.getAvatar());
        onlineUser.setRoles(principal.getRoleKeys() == null ? new LinkedHashSet<>() : new LinkedHashSet<>(principal.getRoleKeys()));
        onlineUser.setLoginTime(principal.getLoginTime());
        onlineUser.setExpireTime(remainingSeconds >= 0
                ? System.currentTimeMillis() + remainingSeconds * MILLIS_SECOND
                : principal.getExpireTime());
        onlineUser.setRemainingSeconds(remainingSeconds >= 0 ? remainingSeconds : null);
        onlineUser.setCurrentLogin(Objects.equals(rawToken, currentToken));
        return onlineUser;
    }

    private boolean canAccess(OnlineUserDTO onlineUser, boolean isAdmin, Long currentTenantId) {
        if (onlineUser == null) {
            return false;
        }
        if (isAdmin) {
            return true;
        }
        return currentTenantId == null || Objects.equals(currentTenantId, onlineUser.getTenantId());
    }

    private boolean matchQuery(OnlineUserDTO onlineUser, OnlineUserQuery query) {
        if (onlineUser == null || query == null) {
            return true;
        }
        if (StringUtils.hasText(query.getUsername()) && !containsIgnoreCase(onlineUser.getUsername(), query.getUsername())) {
            return false;
        }
        if (StringUtils.hasText(query.getNickName()) && !containsIgnoreCase(onlineUser.getNickName(), query.getNickName())) {
            return false;
        }
        if (StringUtils.hasText(query.getDeptName()) && !containsIgnoreCase(onlineUser.getDeptName(), query.getDeptName())) {
            return false;
        }
        return query.getTenantId() == null || Objects.equals(query.getTenantId(), onlineUser.getTenantId());
    }

    private boolean containsIgnoreCase(String source, String keyword) {
        return StringUtils.hasText(source)
                && StringUtils.hasText(keyword)
                && source.toLowerCase().contains(keyword.trim().toLowerCase());
    }

    private String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashed = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashed);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }

    private String maskToken(String token) {
        if (token.length() <= 8) {
            return "****";
        }
        return token.substring(0, 4) + "****" + token.substring(token.length() - 4);
    }

    private int normalizePageNum(Integer pageNum) {
        return pageNum == null || pageNum < 1 ? 1 : pageNum;
    }

    private int normalizePageSize(Integer pageSize) {
        return pageSize == null || pageSize < 1 ? 20 : pageSize;
    }
}
