package com.cloudflow.workflow.strategy.impl;

import com.cloudflow.workflow.domain.WfNodeConfig;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.service.WorkflowDepartmentLeaders;
import com.cloudflow.workflow.service.WorkflowDirectoryService;
import com.cloudflow.workflow.strategy.AssignUserStrategy;
import com.cloudflow.workflow.strategy.AssigneeResolutionException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 部门负责人 / 直属领导分配策略（100% 校验租户与启用态，无负责人则逐级上溯或报错）。
 */
@Component
@RequiredArgsConstructor
public class DeptManagerAssignStrategy implements AssignUserStrategy {

    private final WorkflowDirectoryService directoryService;

    @Override
    public Long resolve(WfNodeConfig node, WfProcessInstance instance) {
        DirectoryUserVO starter = instance.getStartUserId() == null ? null
                : directoryService.getActiveUser(instance.getTenantId(), instance.getStartUserId());
        if (starter == null || !starter.isActive()) {
            throw new AssigneeResolutionException("流程发起人不存在或已停用");
        }
        DirectoryUserVO leader = WorkflowDepartmentLeaders.find(starter.getDeptId(), instance.getTenantId(), directoryService);
        if (leader == null) {
            throw new AssigneeResolutionException("本部门及上级部门均无有效负责人，请补齐部门负责人后发起");
        }
        return leader.getUserId();
    }

    public Long resolveLeaderFromDeptField(DirectoryDeptVO department) {
        DirectoryUserVO leader = WorkflowDepartmentLeaders.activeLeader(department, directoryService);
        return leader == null ? null : leader.getUserId();
    }

    @Override
    public List<Long> resolveMultiple(WfNodeConfig node, WfProcessInstance instance) {
        return List.of(resolve(node, instance));
    }

    @Override
    public boolean supports(String approverType) {
        return "DEPT_MANAGER".equals(approverType) || "DIRECT_LEADER".equals(approverType);
    }

    @Override
    public String getDescription(String approverType, String approverValue) {
        return "DIRECT_LEADER".equals(approverType) ? "直属领导" : "部门经理";
    }
}
