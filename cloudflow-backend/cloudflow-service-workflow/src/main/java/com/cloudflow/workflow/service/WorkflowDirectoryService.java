package com.cloudflow.workflow.service;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.domain.dto.directory.AuthDirectoryResolveReq;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryRoleVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.service.remote.RemoteAuthClient;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 工作流统一组织与用户目录解析服务（100% 走 cloudflow-auth /inner/auth/users/resolve，禁止跨库直查 sys_* 表）。
 * 内置轻量 30 秒本地短缓存，避免同一审批链路重复远程调用。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowDirectoryService {

    private static final long CACHE_TTL_MILLIS = 30_000L;

    private final RemoteAuthClient remoteAuthClient;
    private final Map<String, CacheEntry<DirectoryUserVO>> userCache = new ConcurrentHashMap<>();
    private final Map<String, CacheEntry<DirectoryDeptVO>> deptCache = new ConcurrentHashMap<>();
    private final Map<String, CacheEntry<Boolean>> adminCache = new ConcurrentHashMap<>();

    public DirectoryUserVO getUser(Long tenantId, Long userId, boolean includeInactive) {
        if (userId == null) {
            return null;
        }
        Long effectiveTenantId = resolveTenantId(tenantId);
        String key = effectiveTenantId + ":" + userId + ":" + includeInactive;
        DirectoryUserVO cached = readCache(userCache, key);
        if (cached != null) {
            return cached;
        }
        List<DirectoryUserVO> users = listUsersByIds(effectiveTenantId, Collections.singletonList(userId), includeInactive);
        if (users.isEmpty()) {
            return null;
        }
        DirectoryUserVO found = users.get(0);
        writeCache(userCache, key, found);
        return found;
    }

    public DirectoryUserVO getActiveUser(Long tenantId, Long userId) {
        DirectoryUserVO user = getUser(tenantId, userId, false);
        return user != null && user.isActive() ? user : null;
    }

    public List<DirectoryUserVO> listUsersByIds(Long tenantId, Collection<Long> userIds, boolean includeInactive) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> cleanIds = userIds.stream().filter(Objects::nonNull).distinct().toList();
        if (cleanIds.isEmpty()) {
            return Collections.emptyList();
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(resolveTenantId(tenantId));
        req.setUserIds(cleanIds);
        req.setIncludeInactive(includeInactive);
        AuthDirectoryResolveVO resp = callResolve(req);
        return resp != null && resp.getUsers() != null ? resp.getUsers() : Collections.emptyList();
    }

    public Map<Long, DirectoryUserVO> mapUsersByIds(Long tenantId, Collection<Long> userIds, boolean includeInactive) {
        List<DirectoryUserVO> users = listUsersByIds(tenantId, userIds, includeInactive);
        Map<Long, DirectoryUserVO> map = new LinkedHashMap<>();
        for (DirectoryUserVO u : users) {
            if (u != null && u.getUserId() != null) {
                map.putIfAbsent(u.getUserId(), u);
            }
        }
        return map;
    }

    public Map<Long, String> resolveUserDisplayNames(Long tenantId, Collection<Long> userIds) {
        Map<Long, DirectoryUserVO> map = mapUsersByIds(tenantId, userIds, true);
        Map<Long, String> names = new LinkedHashMap<>();
        for (Map.Entry<Long, DirectoryUserVO> entry : map.entrySet()) {
            names.put(entry.getKey(), entry.getValue().displayName());
        }
        return names;
    }

    public String resolveUserDisplayName(Long tenantId, Long userId) {
        if (userId == null) {
            return "";
        }
        DirectoryUserVO user = getUser(tenantId, userId, true);
        return user != null ? user.displayName() : "用户" + userId;
    }

    public List<DirectoryUserVO> listActiveUsersByNames(Long tenantId, Collection<String> userNames) {
        if (userNames == null || userNames.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> clean = userNames.stream().filter(StringUtils::hasText).map(String::trim).distinct().toList();
        if (clean.isEmpty()) {
            return Collections.emptyList();
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(resolveTenantId(tenantId));
        req.setUserNames(clean);
        req.setIncludeInactive(false);
        AuthDirectoryResolveVO resp = callResolve(req);
        return resp != null && resp.getUsers() != null ? resp.getUsers() : Collections.emptyList();
    }

    public List<DirectoryUserVO> listActiveUsersByDeptIds(Long tenantId, Collection<Long> deptIds) {
        if (deptIds == null || deptIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> clean = deptIds.stream().filter(Objects::nonNull).distinct().toList();
        if (clean.isEmpty()) {
            return Collections.emptyList();
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(resolveTenantId(tenantId));
        req.setDeptIds(clean);
        req.setIncludeInactive(false);
        AuthDirectoryResolveVO resp = callResolve(req);
        return resp != null && resp.getUsers() != null ? resp.getUsers() : Collections.emptyList();
    }

    public List<DirectoryUserVO> listActiveUsersByRoles(Long tenantId,
                                                        Collection<Long> roleIds,
                                                        Collection<String> roleKeys,
                                                        Collection<String> roleNames) {
        boolean hasIds = roleIds != null && !roleIds.isEmpty();
        boolean hasKeys = roleKeys != null && !roleKeys.isEmpty();
        boolean hasNames = roleNames != null && !roleNames.isEmpty();
        if (!hasIds && !hasKeys && !hasNames) {
            return Collections.emptyList();
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(resolveTenantId(tenantId));
        if (hasIds) {
            req.setRoleIds(roleIds.stream().filter(Objects::nonNull).distinct().toList());
        }
        if (hasKeys) {
            req.setRoleKeys(roleKeys.stream().filter(StringUtils::hasText).map(String::trim).distinct().toList());
        }
        if (hasNames) {
            req.setRoleNames(roleNames.stream().filter(StringUtils::hasText).map(String::trim).distinct().toList());
        }
        req.setIncludeInactive(false);
        AuthDirectoryResolveVO resp = callResolve(req);
        return resp != null && resp.getUsers() != null ? resp.getUsers() : Collections.emptyList();
    }

    public List<DirectoryUserVO> listAllActiveTenantUsers(Long tenantId) {
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(resolveTenantId(tenantId));
        req.setIncludeAllTenantUsers(true);
        req.setIncludeInactive(false);
        AuthDirectoryResolveVO resp = callResolve(req);
        return resp != null && resp.getUsers() != null ? resp.getUsers() : Collections.emptyList();
    }

    public DirectoryDeptVO getDept(Long tenantId, Long deptId) {
        if (deptId == null) {
            return null;
        }
        Long effectiveTenantId = resolveTenantId(tenantId);
        String key = effectiveTenantId + ":" + deptId;
        DirectoryDeptVO cached = readCache(deptCache, key);
        if (cached != null) {
            return cached;
        }
        List<DirectoryDeptVO> depts = listDeptsByIds(effectiveTenantId, Collections.singletonList(deptId));
        if (depts.isEmpty()) {
            return null;
        }
        DirectoryDeptVO found = depts.get(0);
        writeCache(deptCache, key, found);
        return found;
    }

    public List<DirectoryDeptVO> listDeptsByIds(Long tenantId, Collection<Long> deptIds) {
        if (deptIds == null || deptIds.isEmpty()) {
            return Collections.emptyList();
        }
        List<Long> clean = deptIds.stream().filter(Objects::nonNull).distinct().toList();
        if (clean.isEmpty()) {
            return Collections.emptyList();
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(resolveTenantId(tenantId));
        req.setDeptIds(clean);
        AuthDirectoryResolveVO resp = callResolve(req);
        return resp != null && resp.getDepts() != null ? resp.getDepts() : Collections.emptyList();
    }

    public List<DirectoryDeptVO> listDeptsByNames(Long tenantId, Collection<String> deptNames) {
        if (deptNames == null || deptNames.isEmpty()) {
            return Collections.emptyList();
        }
        List<String> clean = deptNames.stream().filter(StringUtils::hasText).map(String::trim).distinct().toList();
        if (clean.isEmpty()) {
            return Collections.emptyList();
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(resolveTenantId(tenantId));
        req.setDeptNames(clean);
        AuthDirectoryResolveVO resp = callResolve(req);
        return resp != null && resp.getDepts() != null ? resp.getDepts() : Collections.emptyList();
    }

    public List<DirectoryDeptVO> listAllTenantDepts(Long tenantId) {
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(resolveTenantId(tenantId));
        req.setIncludeAllTenantDepts(true);
        AuthDirectoryResolveVO resp = callResolve(req);
        return resp != null && resp.getDepts() != null ? resp.getDepts() : Collections.emptyList();
    }

    public List<DirectoryRoleVO> listRoles(Long tenantId,
                                           Collection<Long> roleIds,
                                           Collection<String> roleKeys,
                                           Collection<String> roleNames) {
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(resolveTenantId(tenantId));
        if (roleIds != null && !roleIds.isEmpty()) {
            req.setRoleIds(roleIds.stream().filter(Objects::nonNull).distinct().toList());
        }
        if (roleKeys != null && !roleKeys.isEmpty()) {
            req.setRoleKeys(roleKeys.stream().filter(StringUtils::hasText).map(String::trim).distinct().toList());
        }
        if (roleNames != null && !roleNames.isEmpty()) {
            req.setRoleNames(roleNames.stream().filter(StringUtils::hasText).map(String::trim).distinct().toList());
        }
        AuthDirectoryResolveVO resp = callResolve(req);
        return resp != null && resp.getRoles() != null ? resp.getRoles() : Collections.emptyList();
    }

    public List<DirectoryRoleVO> listAllTenantRoles(Long tenantId) {
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(resolveTenantId(tenantId));
        req.setIncludeAllTenantRoles(true);
        AuthDirectoryResolveVO resp = callResolve(req);
        return resp != null && resp.getRoles() != null ? resp.getRoles() : Collections.emptyList();
    }

    public boolean isAdmin(Long tenantId, Long userId) {
        if (userId == null) {
            return false;
        }
        Long effectiveTenantId = resolveTenantId(tenantId);
        String key = effectiveTenantId + ":" + userId;
        Boolean cached = readCache(adminCache, key);
        if (cached != null) {
            return cached;
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(effectiveTenantId);
        req.setCheckAdminUserId(userId);
        AuthDirectoryResolveVO resp = callResolve(req);
        boolean admin = resp != null && Boolean.TRUE.equals(resp.getAdmin());
        writeCache(adminCache, key, admin);
        return admin;
    }

    public List<String> getUserRoleKeys(Long tenantId, Long userId) {
        if (userId == null) {
            return Collections.emptyList();
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(resolveTenantId(tenantId));
        req.setCheckAdminUserId(userId);
        AuthDirectoryResolveVO resp = callResolve(req);
        return resp != null && resp.getUserRoleKeys() != null ? resp.getUserRoleKeys() : Collections.emptyList();
    }

    public List<Long> listActiveAdminUserIds(Long tenantId) {
        List<DirectoryUserVO> admins = listActiveUsersByRoles(
                tenantId, null, List.of("admin", "super_admin"), null);
        Set<Long> ids = new LinkedHashSet<>();
        for (DirectoryUserVO u : admins) {
            if (u != null && u.getUserId() != null && u.isActive()) {
                ids.add(u.getUserId());
            }
        }
        return new ArrayList<>(ids);
    }

    public Set<Long> filterActiveUserIds(Long tenantId, Collection<Long> userIds) {
        List<DirectoryUserVO> users = listUsersByIds(tenantId, userIds, false);
        Set<Long> active = new LinkedHashSet<>();
        for (DirectoryUserVO u : users) {
            if (u != null && u.getUserId() != null && u.isActive()) {
                active.add(u.getUserId());
            }
        }
        return active;
    }

    private AuthDirectoryResolveVO callResolve(AuthDirectoryResolveReq req) {
        try {
            R<AuthDirectoryResolveVO> result = remoteAuthClient.resolve(req);
            if (result != null && result.isSuccess()) {
                return result.getData();
            }
        } catch (Exception ex) {
            log.warn("调用 cloudflow-auth 目录解析失败: tenantId={}, err={}", req.getTenantId(), ex.getMessage());
        }
        return null;
    }

    private Long resolveTenantId(Long tenantId) {
        return tenantId != null ? tenantId : UserContext.getTenantId();
    }

    private <T> T readCache(Map<String, CacheEntry<T>> map, String key) {
        CacheEntry<T> entry = map.get(key);
        if (entry == null) {
            return null;
        }
        if (System.currentTimeMillis() > entry.expireAt) {
            map.remove(key);
            return null;
        }
        return entry.value;
    }

    private <T> void writeCache(Map<String, CacheEntry<T>> map, String key, T value) {
        if (map.size() > 4096) {
            map.clear();
        }
        map.put(key, new CacheEntry<>(value, System.currentTimeMillis() + CACHE_TTL_MILLIS));
    }

    private static final class CacheEntry<T> {
        private final T value;
        private final long expireAt;

        private CacheEntry(T value, long expireAt) {
            this.value = value;
            this.expireAt = expireAt;
        }
    }
}
