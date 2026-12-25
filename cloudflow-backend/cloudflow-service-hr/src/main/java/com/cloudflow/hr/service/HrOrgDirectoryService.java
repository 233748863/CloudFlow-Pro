package com.cloudflow.hr.service;

import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.hr.client.AuthServiceClient;
import com.cloudflow.hr.client.vo.DeptTreeVO;
import com.cloudflow.hr.client.vo.DeptVO;
import com.cloudflow.hr.client.vo.PostVO;
import com.cloudflow.hr.client.vo.UserVO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * HR 组织目录服务。
 * 统一通过 Auth Feign 契约读取部门、岗位与用户信息，消除 HR 对 sys_dept / sys_post 的跨库直查。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class HrOrgDirectoryService {

    private static final long DEFAULT_TENANT_ID = 100000L;

    private final AuthServiceClient authServiceClient;

    public List<DeptTreeVO> getDeptTree(Long tenantId) {
        long resolvedTenantId = tenantId != null ? tenantId : currentTenantId();
        R<List<DeptTreeVO>> response = authServiceClient.getDeptTree(resolvedTenantId);
        if (response == null || !response.isSuccess() || response.getData() == null) {
            return Collections.emptyList();
        }
        return response.getData();
    }

    public List<PostVO> getPostList(Long tenantId) {
        long resolvedTenantId = tenantId != null ? tenantId : currentTenantId();
        R<List<PostVO>> response = authServiceClient.getPostList(resolvedTenantId);
        if (response == null || !response.isSuccess() || response.getData() == null) {
            return Collections.emptyList();
        }
        return response.getData();
    }

    public String findDeptName(Long tenantId, Long deptId) {
        if (deptId == null) {
            return null;
        }
        Map<Long, DeptTreeVO> flatDepts = flattenDeptTree(getDeptTree(tenantId));
        DeptTreeVO node = flatDepts.get(deptId);
        if (node != null && StringUtils.hasText(node.getDeptName())) {
            return node.getDeptName();
        }
        R<DeptVO> response = authServiceClient.getDeptById(deptId);
        if (response != null && response.isSuccess() && response.getData() != null) {
            return response.getData().getDeptName();
        }
        return null;
    }

    public Map<Long, String> findDeptNames(Long tenantId, Collection<Long> deptIds) {
        if (deptIds == null || deptIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, DeptTreeVO> flatDepts = flattenDeptTree(getDeptTree(tenantId));
        Map<Long, String> result = new LinkedHashMap<>();
        for (Long deptId : deptIds) {
            if (deptId == null || result.containsKey(deptId)) {
                continue;
            }
            DeptTreeVO node = flatDepts.get(deptId);
            if (node != null && StringUtils.hasText(node.getDeptName())) {
                result.put(deptId, node.getDeptName());
            } else {
                R<DeptVO> single = authServiceClient.getDeptById(deptId);
                if (single != null && single.isSuccess() && single.getData() != null
                        && StringUtils.hasText(single.getData().getDeptName())) {
                    result.put(deptId, single.getData().getDeptName());
                }
            }
        }
        return result;
    }

    public boolean activeDepartmentExists(Long tenantId, Long deptId) {
        if (deptId == null) {
            return false;
        }
        Map<Long, DeptTreeVO> flatDepts = flattenDeptTree(getDeptTree(tenantId));
        DeptTreeVO node = flatDepts.get(deptId);
        if (node != null) {
            return node.getStatus() == null || Objects.equals(node.getStatus(), 0);
        }
        R<DeptVO> response = authServiceClient.getDeptById(deptId);
        if (response != null && response.isSuccess() && response.getData() != null) {
            Integer status = response.getData().getStatus();
            return status == null || Objects.equals(status, 0);
        }
        return false;
    }

    public String findPostName(Long tenantId, Long postId) {
        if (postId == null) {
            return null;
        }
        for (PostVO post : getPostList(tenantId)) {
            if (Objects.equals(post.getPostId(), postId)) {
                return post.getPostName();
            }
        }
        R<PostVO> response = authServiceClient.getPostById(postId);
        if (response != null && response.isSuccess() && response.getData() != null) {
            return response.getData().getPostName();
        }
        return null;
    }

    public Map<Long, String> findPostNames(Long tenantId, Collection<Long> postIds) {
        if (postIds == null || postIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<Long, String> allPosts = new LinkedHashMap<>();
        for (PostVO post : getPostList(tenantId)) {
            if (post.getPostId() != null && StringUtils.hasText(post.getPostName())) {
                allPosts.put(post.getPostId(), post.getPostName());
            }
        }
        Map<Long, String> result = new LinkedHashMap<>();
        for (Long postId : postIds) {
            if (postId == null || result.containsKey(postId)) {
                continue;
            }
            String name = allPosts.get(postId);
            if (name != null) {
                result.put(postId, name);
            }
        }
        return result;
    }

    public Map<Long, UserVO> batchGetUsers(Collection<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<Long> distinctIds = new ArrayList<>();
        for (Long userId : userIds) {
            if (userId != null && !distinctIds.contains(userId)) {
                distinctIds.add(userId);
            }
        }
        if (distinctIds.isEmpty()) {
            return Collections.emptyMap();
        }
        R<List<UserVO>> response = authServiceClient.batchGetUsers(distinctIds);
        if (response == null || !response.isSuccess() || response.getData() == null) {
            return Collections.emptyMap();
        }
        Map<Long, UserVO> map = new LinkedHashMap<>();
        for (UserVO user : response.getData()) {
            if (user != null && user.getUserId() != null) {
                map.put(user.getUserId(), user);
            }
        }
        return map;
    }

    private Map<Long, DeptTreeVO> flattenDeptTree(List<DeptTreeVO> roots) {
        Map<Long, DeptTreeVO> map = new LinkedHashMap<>();
        if (roots == null || roots.isEmpty()) {
            return map;
        }
        collectDeptNodes(roots, map);
        return map;
    }

    private void collectDeptNodes(List<DeptTreeVO> nodes, Map<Long, DeptTreeVO> sink) {
        for (DeptTreeVO node : nodes) {
            if (node == null) {
                continue;
            }
            if (node.getDeptId() != null) {
                sink.put(node.getDeptId(), node);
            }
            if (node.getChildren() != null && !node.getChildren().isEmpty()) {
                collectDeptNodes(node.getChildren(), sink);
            }
        }
    }

    private long currentTenantId() {
        Long tenantId = TenantContext.getTenantId();
        return tenantId != null ? tenantId : DEFAULT_TENANT_ID;
    }
}
