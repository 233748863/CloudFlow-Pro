package com.cloudflow.workflow.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.workflow.domain.vo.WorkflowFormReferenceVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.mapper.WorkflowFormReferenceMapper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 表单引用字段统一解析器：用户/部门走 WorkflowDirectoryService，字典/岗位/职位/员工走本地 XML，彻底杜绝跨库直查 sys_user/sys_dept。
 */
@Service
@RequiredArgsConstructor
public class WorkflowFormReferenceResolver {

    private final WorkflowFormReferenceMapper references;
    private final WorkflowDirectoryService directoryService;

    public PageResult<WorkflowFormReferenceVO> pageReferences(PageQuery query,
                                                              Long tenantId,
                                                              String type,
                                                              boolean onlyActive,
                                                              Long scopeDeptId,
                                                              String dictType) {
        if ("USER_MULTI".equals(type)) {
            Set<Long> allowedDepts = resolveScopeDeptIds(tenantId, scopeDeptId);
            List<DirectoryUserVO> users = directoryService.listAllActiveTenantUsers(tenantId);
            List<WorkflowFormReferenceVO> items = new ArrayList<>();
            for (DirectoryUserVO user : users) {
                if (user == null || user.getUserId() == null) {
                    continue;
                }
                if (onlyActive && !user.isActive()) {
                    continue;
                }
                if (allowedDepts != null && (user.getDeptId() == null || !allowedDepts.contains(user.getDeptId()))) {
                    continue;
                }
                items.add(new WorkflowFormReferenceVO(
                        String.valueOf(user.getUserId()),
                        user.displayName(),
                        user.getDeptId() != null ? String.valueOf(user.getDeptId()) : null));
            }
            return slicePage(items, query);
        }
        if ("DEPT".equals(type) || "DEPT_MULTI".equals(type)) {
            Set<Long> allowedDepts = resolveScopeDeptIds(tenantId, scopeDeptId);
            List<DirectoryDeptVO> depts = directoryService.listAllTenantDepts(tenantId);
            List<WorkflowFormReferenceVO> items = new ArrayList<>();
            for (DirectoryDeptVO dept : depts) {
                if (dept == null || dept.getDeptId() == null) {
                    continue;
                }
                if (onlyActive && !"0".equals(dept.getStatus())) {
                    continue;
                }
                if (allowedDepts != null && !allowedDepts.contains(dept.getDeptId())) {
                    continue;
                }
                items.add(new WorkflowFormReferenceVO(String.valueOf(dept.getDeptId()), dept.getDeptName(), null));
            }
            return slicePage(items, query);
        }
        if ("EMPLOYEE".equals(type) && scopeDeptId != null) {
            Set<Long> allowedDepts = resolveScopeDeptIds(tenantId, scopeDeptId);
            Page<WorkflowFormReferenceVO> allPage = new Page<>(1, 5000);
            List<WorkflowFormReferenceVO> all = references.pageReferences(allPage, tenantId, type, onlyActive, null, dictType).getRecords();
            List<WorkflowFormReferenceVO> filtered = new ArrayList<>();
            for (WorkflowFormReferenceVO item : all) {
                if (item.departmentId() != null && allowedDepts != null) {
                    try {
                        if (!allowedDepts.contains(Long.valueOf(item.departmentId()))) {
                            continue;
                        }
                    } catch (NumberFormatException ignored) {
                        continue;
                    }
                }
                filtered.add(item);
            }
            return slicePage(filtered, query);
        }
        Page<WorkflowFormReferenceVO> page = query.<WorkflowFormReferenceVO>build();
        page.setCurrent(Math.max(1, page.getCurrent()));
        return PageResult.build(references.pageReferences(page, tenantId, type, onlyActive, null, dictType));
    }

    public Map<String, Object> findReference(Long tenantId, String type, long referenceId, boolean onlyActive) {
        if ("USER_MULTI".equals(type)) {
            DirectoryUserVO user = directoryService.getUser(tenantId, referenceId, !onlyActive);
            if (user == null || (onlyActive && !user.isActive())) {
                return null;
            }
            DirectoryDeptVO dept = user.getDeptId() != null ? directoryService.getDept(tenantId, user.getDeptId()) : null;
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", String.valueOf(user.getUserId()));
            map.put("name", user.displayName());
            map.put("deptId", user.getDeptId() != null ? String.valueOf(user.getDeptId()) : null);
            map.put("deptName", dept != null ? dept.getDeptName() : null);
            map.put("deptAncestors", buildAncestors(tenantId, user.getDeptId()));
            return map;
        }
        if ("DEPT".equals(type) || "DEPT_MULTI".equals(type)) {
            DirectoryDeptVO dept = directoryService.getDept(tenantId, referenceId);
            if (dept == null || (onlyActive && !"0".equals(dept.getStatus()))) {
                return null;
            }
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("id", String.valueOf(dept.getDeptId()));
            map.put("deptId", String.valueOf(dept.getDeptId()));
            map.put("deptName", dept.getDeptName());
            map.put("name", dept.getDeptName());
            map.put("deptAncestors", buildAncestors(tenantId, dept.getDeptId()));
            return map;
        }
        Map<String, Object> source = references.findReference(tenantId, type, referenceId, onlyActive);
        if (source == null) {
            return null;
        }
        Map<String, Object> result = new LinkedHashMap<>(source);
        if ("EMPLOYEE".equals(type) && result.get("deptId") != null) {
            try {
                Long deptId = Long.valueOf(String.valueOf(result.get("deptId")));
                DirectoryDeptVO dept = directoryService.getDept(tenantId, deptId);
                if (dept != null) {
                    result.put("deptName", dept.getDeptName());
                    result.put("deptAncestors", buildAncestors(tenantId, deptId));
                }
            } catch (NumberFormatException ignored) {
                // ignore invalid dept id
            }
        }
        return result;
    }

    public List<String> findDictionaryValues(Long tenantId, String dictType) {
        return references.findDictionaryValues(tenantId, dictType);
    }

    public Map<String, Object> findOwnedFormFile(Long tenantId, String userName, long fileId,
                                                 String definitionId, String instanceId, String fieldPath) {
        return references.findOwnedFormFile(tenantId, userName, fileId, definitionId, instanceId, fieldPath);
    }

    private Set<Long> resolveScopeDeptIds(Long tenantId, Long scopeDeptId) {
        if (scopeDeptId == null) {
            return null;
        }
        List<DirectoryDeptVO> depts = directoryService.listAllTenantDepts(tenantId);
        Map<Long, List<Long>> children = new HashMap<>();
        for (DirectoryDeptVO dept : depts) {
            if (dept != null && dept.getDeptId() != null && dept.getParentId() != null) {
                children.computeIfAbsent(dept.getParentId(), ignored -> new ArrayList<>()).add(dept.getDeptId());
            }
        }
        Set<Long> allowed = new HashSet<>();
        List<Long> queue = new ArrayList<>();
        allowed.add(scopeDeptId);
        queue.add(scopeDeptId);
        for (int i = 0; i < queue.size(); i++) {
            Long current = queue.get(i);
            for (Long child : children.getOrDefault(current, List.of())) {
                if (allowed.add(child)) {
                    queue.add(child);
                }
            }
        }
        return allowed;
    }

    private String buildAncestors(Long tenantId, Long deptId) {
        if (deptId == null) {
            return "";
        }
        List<DirectoryDeptVO> depts = directoryService.listAllTenantDepts(tenantId);
        Map<Long, DirectoryDeptVO> byId = new HashMap<>();
        for (DirectoryDeptVO d : depts) {
            if (d != null && d.getDeptId() != null) {
                byId.put(d.getDeptId(), d);
            }
        }
        List<String> chain = new ArrayList<>();
        Set<Long> visited = new HashSet<>();
        DirectoryDeptVO cursor = byId.get(deptId);
        while (cursor != null && cursor.getParentId() != null && cursor.getParentId() > 0 && visited.add(cursor.getParentId())) {
            chain.add(String.valueOf(cursor.getParentId()));
            cursor = byId.get(cursor.getParentId());
        }
        return String.join(",", chain);
    }

    private PageResult<WorkflowFormReferenceVO> slicePage(List<WorkflowFormReferenceVO> items, PageQuery query) {
        int pageNum = query != null && query.getPageNum() != null ? Math.max(1, query.getPageNum()) : 1;
        int pageSize = query != null && query.getPageSize() != null ? Math.max(1, query.getPageSize()) : 20;
        int from = Math.min((pageNum - 1) * pageSize, items.size());
        int to = Math.min(from + pageSize, items.size());
        return new PageResult<>(items.subList(from, to), (long) items.size(), (long) pageNum, (long) pageSize);
    }
}
