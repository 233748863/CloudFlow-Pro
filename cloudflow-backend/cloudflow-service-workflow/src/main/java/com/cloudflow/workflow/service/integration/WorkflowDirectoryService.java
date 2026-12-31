package com.cloudflow.workflow.service.integration;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.client.RemoteAuthClient;
import com.cloudflow.workflow.client.RemoteHrApprovalService;
import com.cloudflow.workflow.domain.dto.directory.AuthDirectoryResolveReq;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryRoleVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.exception.WorkflowException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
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

/**
 * 组织与用户目录服务（严格不缓存网络/远端异常，彻底修复旧版异常缓存导致误判非管理员缺陷）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowDirectoryService {

    private static final long TTL_MS = 60_000L;

    private final RemoteAuthClient remoteAuthClient;
    private final RemoteHrApprovalService remoteHrApprovalService;

    private final Map<String, CacheEntry<DirectoryUserVO>> userCache = new ConcurrentHashMap<>();
    private final Map<String, CacheEntry<List<DirectoryDeptVO>>> deptListCache = new ConcurrentHashMap<>();
    private final Map<String, CacheEntry<Boolean>> adminCache = new ConcurrentHashMap<>();

    public DirectoryUserVO getUser(Long tenantId, Long userId) {
        if (tenantId == null || userId == null) {
            return null;
        }
        String key = tenantId + ":" + userId;
        CacheEntry<DirectoryUserVO> cached = userCache.get(key);
        if (cached != null && !cached.expired()) {
            return cached.value;
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(tenantId);
        req.setUserIds(List.of(userId));
        req.setIncludeInactive(Boolean.TRUE);
        AuthDirectoryResolveVO resp = callResolve(req);
        if (resp.getUsers() == null || resp.getUsers().isEmpty()) {
            return null;
        }
        DirectoryUserVO user = resp.getUsers().get(0);
        userCache.put(key, new CacheEntry<>(user, System.currentTimeMillis() + TTL_MS));
        return user;
    }

    public DirectoryUserVO getActiveUser(Long tenantId, Long userId) {
        DirectoryUserVO user = getUser(tenantId, userId);
        return user != null && user.isActive() ? user : null;
    }

    public Map<Long, DirectoryUserVO> getUsersByIds(Long tenantId, List<Long> userIds) {
        if (tenantId == null || userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<Long> uniqueIds = new LinkedHashSet<>();
        Map<Long, DirectoryUserVO> result = new LinkedHashMap<>();
        long now = System.currentTimeMillis();
        for (Long id : userIds) {
            if (id == null) {
                continue;
            }
            CacheEntry<DirectoryUserVO> cached = userCache.get(tenantId + ":" + id);
            if (cached != null && !cached.expired()) {
                result.put(id, cached.value);
            } else {
                uniqueIds.add(id);
            }
        }
        if (!uniqueIds.isEmpty()) {
            AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
            req.setTenantId(tenantId);
            req.setUserIds(new ArrayList<>(uniqueIds));
            req.setIncludeInactive(Boolean.TRUE);
            AuthDirectoryResolveVO resp = callResolve(req);
            if (resp.getUsers() != null) {
                for (DirectoryUserVO u : resp.getUsers()) {
                    if (u != null && u.getUserId() != null) {
                        userCache.put(tenantId + ":" + u.getUserId(), new CacheEntry<>(u, now + TTL_MS));
                        result.put(u.getUserId(), u);
                    }
                }
            }
        }
        return result;
    }

    public List<DirectoryUserVO> listUsersByRoleCodes(Long tenantId, List<String> roleCodes) {
        if (tenantId == null || roleCodes == null || roleCodes.isEmpty()) {
            return Collections.emptyList();
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(tenantId);
        req.setRoleKeys(roleCodes);
        req.setIncludeInactive(Boolean.FALSE);
        AuthDirectoryResolveVO resp = callResolve(req);
        return filterActive(resp.getUsers());
    }

    public List<DirectoryUserVO> listUsersByDeptIds(Long tenantId, List<Long> deptIds) {
        if (tenantId == null || deptIds == null || deptIds.isEmpty()) {
            return Collections.emptyList();
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(tenantId);
        req.setDeptIds(deptIds);
        req.setIncludeInactive(Boolean.FALSE);
        AuthDirectoryResolveVO resp = callResolve(req);
        return filterActive(resp.getUsers());
    }

    public List<DirectoryDeptVO> listAllTenantDepts(Long tenantId) {
        if (tenantId == null) {
            return Collections.emptyList();
        }
        String key = String.valueOf(tenantId);
        CacheEntry<List<DirectoryDeptVO>> cached = deptListCache.get(key);
        if (cached != null && !cached.expired()) {
            return cached.value;
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(tenantId);
        req.setIncludeAllTenantDepts(Boolean.TRUE);
        AuthDirectoryResolveVO resp = callResolve(req);
        List<DirectoryDeptVO> depts = resp.getDepts() == null ? Collections.emptyList() : resp.getDepts();
        deptListCache.put(key, new CacheEntry<>(depts, System.currentTimeMillis() + TTL_MS));
        return depts;
    }

    public List<DirectoryRoleVO> listAllTenantRoles(Long tenantId) {
        if (tenantId == null) {
            return Collections.emptyList();
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(tenantId);
        req.setIncludeAllTenantRoles(Boolean.TRUE);
        AuthDirectoryResolveVO resp = callResolve(req);
        return resp.getRoles() == null ? Collections.emptyList() : resp.getRoles();
    }

    public List<DirectoryUserVO> listAllTenantActiveUsers(Long tenantId) {
        if (tenantId == null) {
            return Collections.emptyList();
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(tenantId);
        req.setIncludeAllTenantUsers(Boolean.TRUE);
        req.setIncludeInactive(Boolean.FALSE);
        AuthDirectoryResolveVO resp = callResolve(req);
        return filterActive(resp.getUsers());
    }

    public DirectoryDeptVO getDept(Long tenantId, Long deptId) {
        if (tenantId == null || deptId == null) {
            return null;
        }
        for (DirectoryDeptVO dept : listAllTenantDepts(tenantId)) {
            if (Objects.equals(dept.getDeptId(), deptId)) {
                return dept;
            }
        }
        return null;
    }

    /**
     * 获取从指定部门向上追溯的完整部门链路（包含自身 -> 父部门 -> ... -> 根部门）。
     */
    public List<DirectoryDeptVO> getDeptChain(Long tenantId, Long startDeptId) {
        if (tenantId == null || startDeptId == null) {
            return Collections.emptyList();
        }
        Map<Long, DirectoryDeptVO> deptMap = new HashMap<>();
        for (DirectoryDeptVO dept : listAllTenantDepts(tenantId)) {
            if (dept.getDeptId() != null) {
                deptMap.put(dept.getDeptId(), dept);
            }
        }
        List<DirectoryDeptVO> chain = new ArrayList<>();
        Set<Long> visited = new LinkedHashSet<>();
        Long cursor = startDeptId;
        while (cursor != null && cursor > 0L && visited.add(cursor)) {
            DirectoryDeptVO dept = deptMap.get(cursor);
            if (dept == null) {
                break;
            }
            chain.add(dept);
            cursor = dept.getParentId();
        }
        return chain;
    }

    public boolean isAdmin(Long tenantId, Long userId) {
        if (tenantId == null || userId == null) {
            return false;
        }
        String key = tenantId + ":" + userId;
        CacheEntry<Boolean> cached = adminCache.get(key);
        if (cached != null && !cached.expired()) {
            return Boolean.TRUE.equals(cached.value);
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(tenantId);
        req.setCheckAdminUserId(userId);
        AuthDirectoryResolveVO resp = callResolve(req);
        boolean admin = Boolean.TRUE.equals(resp.getAdmin());
        adminCache.put(key, new CacheEntry<>(admin, System.currentTimeMillis() + TTL_MS));
        return admin;
    }

    public Set<String> getUserRoleKeys(Long tenantId, Long userId) {
        if (tenantId == null || userId == null) {
            return Collections.emptySet();
        }
        AuthDirectoryResolveReq req = new AuthDirectoryResolveReq();
        req.setTenantId(tenantId);
        req.setCheckAdminUserId(userId);
        AuthDirectoryResolveVO resp = callResolve(req);
        if (resp.getUserRoleKeys() == null) {
            return Collections.emptySet();
        }
        return new LinkedHashSet<>(resp.getUserRoleKeys());
    }

    /**
     * 批量查询 HR 职级数值与权重映射（用于多级主管职级封顶与职级权重票签）。
     */
    public Map<Long, Integer> getUserJobLevels(Long tenantId, List<Long> userIds) {
        Map<Long, Integer> levels = new HashMap<>();
        if (tenantId == null || userIds == null || userIds.isEmpty()) {
            return levels;
        }
        try {
            R<List<Map<String, Object>>> res = remoteHrApprovalService.listJobLevels(tenantId, userIds);
            if (res == null || !res.isSuccess() || res.getData() == null) {
                return levels;
            }
            for (Map<String, Object> row : res.getData()) {
                Long uid = toLong(row.get("userId"));
                Integer level = toInt(row.get("jobLevel"));
                if (level == null) {
                    level = toInt(row.get("level"));
                }
                if (uid != null && level != null) {
                    levels.put(uid, level);
                }
            }
        } catch (Exception ex) {
            log.warn("[Directory] 查询 HR 职级失败 tenantId={} err={}", tenantId, ex.getMessage());
        }
        return levels;
    }

    public Map<Long, BigDecimal> getUserJobLevelWeights(Long tenantId, List<Long> userIds) {
        Map<Long, Integer> levels = getUserJobLevels(tenantId, userIds);
        Map<Long, BigDecimal> weights = new HashMap<>();
        for (Long uid : userIds) {
            int lv = levels.getOrDefault(uid, 1);
            weights.put(uid, BigDecimal.valueOf(Math.max(1, lv)));
        }
        return weights;
    }

    public String getUserDisplayName(Long tenantId, Long userId) {
        DirectoryUserVO user = getUser(tenantId, userId);
        return user != null ? user.displayName() : (userId != null ? "用户" + userId : "");
    }

    public void evictTenant(Long tenantId) {
        if (tenantId == null) {
            return;
        }
        String prefix = tenantId + ":";
        userCache.keySet().removeIf(k -> k.startsWith(prefix));
        adminCache.keySet().removeIf(k -> k.startsWith(prefix));
        deptListCache.remove(String.valueOf(tenantId));
    }

    private AuthDirectoryResolveVO callResolve(AuthDirectoryResolveReq req) {
        try {
            R<AuthDirectoryResolveVO> res = remoteAuthClient.resolve(req);
            if (res == null || !res.isSuccess() || res.getData() == null) {
                throw new WorkflowException("DIRECTORY_UNAVAILABLE", "组织目录服务暂不可用，请稍后重试", 503);
            }
            return res.getData();
        } catch (WorkflowException ex) {
            throw ex;
        } catch (Exception ex) {
            log.error("[Directory] 调用 cloudflow-auth 目录解析失败: {}", ex.getMessage());
            throw new WorkflowException("DIRECTORY_UNAVAILABLE", "组织目录服务通信异常，请稍后重试", 503);
        }
    }

    private List<DirectoryUserVO> filterActive(List<DirectoryUserVO> raw) {
        if (raw == null || raw.isEmpty()) {
            return Collections.emptyList();
        }
        List<DirectoryUserVO> active = new ArrayList<>();
        for (DirectoryUserVO u : raw) {
            if (u != null && u.isActive()) {
                active.add(u);
            }
        }
        return active;
    }

    private Long toLong(Object val) {
        if (val instanceof Number n) {
            return n.longValue();
        }
        if (val == null) {
            return null;
        }
        try {
            return Long.parseLong(String.valueOf(val));
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private Integer toInt(Object val) {
        if (val instanceof Number n) {
            return n.intValue();
        }
        if (val == null) {
            return null;
        }
        String s = String.valueOf(val).replaceAll("[^0-9]", "");
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    private record CacheEntry<T>(T value, long expiresAt) {
        boolean expired() {
            return System.currentTimeMillis() > expiresAt;
        }
    }
}
