package com.cloudflow.workflow.service;

import com.cloudflow.common.core.domain.PageQuery;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.domain.dto.RemoteWorkflowOwnedFileQueryReq;
import com.cloudflow.workflow.domain.vo.RemoteReferenceModels;
import com.cloudflow.workflow.domain.vo.RemoteWorkflowFormFileVO;
import com.cloudflow.workflow.domain.vo.WorkflowFormReferenceVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.service.remote.RemoteAuthReferenceClient;
import com.cloudflow.workflow.service.remote.RemoteHrReferenceClient;
import com.cloudflow.workflow.service.remote.RemoteWorkflowFormFileService;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 表单引用字段统一解析器：全部跨服务主数据（用户/部门/字典/岗位/附件/员工/职位）均经由内部 Feign 接口获取，零跨库直查。
 */
@Service
@RequiredArgsConstructor
public class WorkflowFormReferenceResolver {

    private final WorkflowDirectoryService directoryService;
    private final RemoteAuthReferenceClient authReferenceClient;
    private final RemoteHrReferenceClient hrReferenceClient;
    private final RemoteWorkflowFormFileService formFileService;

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
        if ("EMPLOYEE".equals(type)) {
            Set<Long> allowedDepts = resolveScopeDeptIds(tenantId, scopeDeptId);
            R<List<RemoteReferenceModels.HrEmployeeRefVO>> res =
                    hrReferenceClient.listEmployees(tenantId, tenantId, onlyActive, null);
            List<RemoteReferenceModels.HrEmployeeRefVO> employees =
                    res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
            List<WorkflowFormReferenceVO> items = new ArrayList<>();
            for (RemoteReferenceModels.HrEmployeeRefVO emp : employees) {
                if (emp == null || emp.getId() == null) {
                    continue;
                }
                if (allowedDepts != null && (emp.getDeptId() == null || !allowedDepts.contains(emp.getDeptId()))) {
                    continue;
                }
                items.add(new WorkflowFormReferenceVO(
                        String.valueOf(emp.getId()),
                        emp.getName(),
                        emp.getDeptId() != null ? String.valueOf(emp.getDeptId()) : null));
            }
            return slicePage(items, query);
        }
        if ("POST".equals(type)) {
            R<List<RemoteReferenceModels.PostVO>> res = authReferenceClient.listPosts(tenantId, onlyActive, null, null);
            List<RemoteReferenceModels.PostVO> posts =
                    res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
            List<WorkflowFormReferenceVO> items = new ArrayList<>();
            for (RemoteReferenceModels.PostVO post : posts) {
                if (post == null || post.getPostId() == null) {
                    continue;
                }
                items.add(new WorkflowFormReferenceVO(String.valueOf(post.getPostId()), post.getPostName(), null));
            }
            return slicePage(items, query);
        }
        if ("POSITION".equals(type)) {
            R<List<RemoteReferenceModels.HrPositionRefVO>> res =
                    hrReferenceClient.listPositions(tenantId, tenantId, onlyActive, null);
            List<RemoteReferenceModels.HrPositionRefVO> positions =
                    res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
            List<WorkflowFormReferenceVO> items = new ArrayList<>();
            for (RemoteReferenceModels.HrPositionRefVO position : positions) {
                if (position == null || position.getId() == null) {
                    continue;
                }
                items.add(new WorkflowFormReferenceVO(String.valueOf(position.getId()), position.getPositionName(), null));
            }
            return slicePage(items, query);
        }
        if ("DICT_SELECT".equals(type)) {
            R<List<RemoteReferenceModels.DictDataVO>> res = authReferenceClient.listDictData(tenantId, dictType);
            List<RemoteReferenceModels.DictDataVO> dicts =
                    res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
            List<WorkflowFormReferenceVO> items = new ArrayList<>();
            for (RemoteReferenceModels.DictDataVO item : dicts) {
                if (item == null || item.getDictValue() == null) {
                    continue;
                }
                items.add(new WorkflowFormReferenceVO(item.getDictValue(), item.getDictLabel(), null));
            }
            return slicePage(items, query);
        }
        return slicePage(Collections.emptyList(), query);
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
        if ("EMPLOYEE".equals(type)) {
            R<List<RemoteReferenceModels.HrEmployeeRefVO>> res =
                    hrReferenceClient.listEmployees(tenantId, tenantId, onlyActive, referenceId);
            List<RemoteReferenceModels.HrEmployeeRefVO> list =
                    res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
            if (list.isEmpty()) {
                return null;
            }
            RemoteReferenceModels.HrEmployeeRefVO emp = list.get(0);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", emp.getId());
            result.put("name", emp.getName());
            result.put("employeeNo", emp.getEmployeeNo());
            result.put("deptId", emp.getDeptId());
            result.put("postId", emp.getPostId());
            result.put("postName", resolvePostName(tenantId, emp.getPostId()));
            result.put("positionId", emp.getPositionId());
            result.put("positionName", emp.getPositionName());
            if (emp.getDeptId() != null) {
                DirectoryDeptVO dept = directoryService.getDept(tenantId, emp.getDeptId());
                if (dept != null) {
                    result.put("deptName", dept.getDeptName());
                    result.put("deptAncestors", buildAncestors(tenantId, emp.getDeptId()));
                }
            }
            return result;
        }
        if ("POST".equals(type)) {
            R<List<RemoteReferenceModels.PostVO>> res = authReferenceClient.listPosts(tenantId, onlyActive, referenceId, null);
            List<RemoteReferenceModels.PostVO> list =
                    res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
            if (list.isEmpty()) {
                return null;
            }
            RemoteReferenceModels.PostVO post = list.get(0);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", post.getPostId());
            result.put("postId", post.getPostId());
            result.put("postName", post.getPostName());
            result.put("name", post.getPostName());
            result.put("postCode", post.getPostCode());
            return result;
        }
        if ("POSITION".equals(type)) {
            R<List<RemoteReferenceModels.HrPositionRefVO>> res =
                    hrReferenceClient.listPositions(tenantId, tenantId, onlyActive, referenceId);
            List<RemoteReferenceModels.HrPositionRefVO> list =
                    res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
            if (list.isEmpty()) {
                return null;
            }
            RemoteReferenceModels.HrPositionRefVO pos = list.get(0);
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("id", pos.getId());
            result.put("positionId", pos.getId());
            result.put("positionName", pos.getPositionName());
            result.put("name", pos.getPositionName());
            result.put("postId", pos.getPostId());
            result.put("postName", resolvePostName(tenantId, pos.getPostId()));
            return result;
        }
        return null;
    }

    public List<String> findDictionaryValues(Long tenantId, String dictType) {
        R<List<RemoteReferenceModels.DictDataVO>> res = authReferenceClient.listDictData(tenantId, dictType);
        List<RemoteReferenceModels.DictDataVO> dicts =
                res != null && res.isSuccess() && res.getData() != null ? res.getData() : Collections.emptyList();
        List<String> values = new ArrayList<>(dicts.size());
        for (RemoteReferenceModels.DictDataVO item : dicts) {
            if (item != null && item.getDictValue() != null) {
                values.add(item.getDictValue());
            }
        }
        return values;
    }

    public Map<String, Object> findOwnedFormFile(Long tenantId, String userName, long fileId,
                                                 String definitionId, String instanceId, String fieldPath) {
        RemoteWorkflowOwnedFileQueryReq query = new RemoteWorkflowOwnedFileQueryReq();
        query.setTenantId(tenantId);
        query.setUserName(userName);
        query.setFileId(fileId);
        query.setDefinitionId(definitionId);
        query.setInstanceId(instanceId);
        query.setFieldPath(fieldPath);
        R<RemoteWorkflowFormFileVO> res = formFileService.owned(query);
        RemoteWorkflowFormFileVO file = res != null && res.isSuccess() ? res.getData() : null;
        if (file == null) {
            return null;
        }
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("size", file.getSize());
        map.put("extension", file.getExtension());
        return map;
    }

    private String resolvePostName(Long tenantId, Long postId) {
        if (postId == null) {
            return null;
        }
        R<List<RemoteReferenceModels.PostVO>> res = authReferenceClient.listPosts(tenantId, false, postId, null);
        if (res == null || !res.isSuccess() || res.getData() == null || res.getData().isEmpty()) {
            return null;
        }
        return res.getData().get(0).getPostName();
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
