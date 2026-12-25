package com.cloudflow.workflow.service;

import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * 同租户有效部门负责人解析工具（100% 经由 WorkflowDirectoryService，无 sys_* 直查）。
 */
public final class WorkflowDepartmentLeaders {

    private WorkflowDepartmentLeaders() {
    }

    public static DirectoryUserVO find(Long departmentId, Long tenantId, WorkflowDirectoryService directoryService) {
        if (tenantId == null || departmentId == null || directoryService == null) {
            return null;
        }
        Set<Long> visited = new HashSet<>();
        Long currentId = departmentId;
        while (currentId != null && currentId > 0 && visited.add(currentId)) {
            DirectoryDeptVO department = directoryService.getDept(tenantId, currentId);
            if (department == null || !Objects.equals(tenantId, department.getTenantId())) {
                return null;
            }
            DirectoryUserVO leader = activeLeader(department, directoryService);
            if (leader != null) {
                return leader;
            }
            currentId = department.getParentId();
        }
        return null;
    }

    public static DirectoryUserVO activeLeader(DirectoryDeptVO department, WorkflowDirectoryService directoryService) {
        if (department == null || department.getTenantId() == null || department.getLeaderUserId() == null
                || !"0".equals(department.getStatus())) {
            return null;
        }
        DirectoryUserVO leader = directoryService.getActiveUser(department.getTenantId(), department.getLeaderUserId());
        if (leader != null && Objects.equals(department.getTenantId(), leader.getTenantId()) && leader.isActive()) {
            return leader;
        }
        return null;
    }
}
