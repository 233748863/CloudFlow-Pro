package com.cloudflow.workflow.strategy.impl;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.workflow.domain.WfNodeConfig;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.service.WorkflowDirectoryService;
import com.cloudflow.workflow.strategy.AssignUserStrategy;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 按部门分配策略（100% 校验 tenantId + status=0 + deleted=0，通过 WorkflowDirectoryService 解析）。
 */
@Component
@RequiredArgsConstructor
public class DeptAssignStrategy implements AssignUserStrategy {

    private static final Logger log = LoggerFactory.getLogger(DeptAssignStrategy.class);

    private final WorkflowDirectoryService directoryService;

    @Override
    public Long resolve(WfNodeConfig node, WfProcessInstance instance) {
        List<Long> ids = resolveMultiple(node, instance);
        return ids.isEmpty() ? null : ids.get(0);
    }

    @Override
    public List<Long> resolveMultiple(WfNodeConfig node, WfProcessInstance instance) {
        String value = node.getApproverValue();
        if (!StringUtils.hasText(value)) {
            return new ArrayList<>();
        }
        Long tenantId = instance != null && instance.getTenantId() != null ? instance.getTenantId() : UserContext.getTenantId();
        try {
            Long deptId = Long.valueOf(value.trim());
            List<DirectoryUserVO> users = directoryService.listActiveUsersByDeptIds(tenantId, Collections.singletonList(deptId));
            List<Long> result = new ArrayList<>(users.size());
            for (DirectoryUserVO u : users) {
                if (u != null && u.getUserId() != null && u.isActive()) {
                    result.add(u.getUserId());
                }
            }
            return result;
        } catch (NumberFormatException e) {
            log.warn("[DeptAssignStrategy] 无效的部门ID: {}", value);
            return new ArrayList<>();
        }
    }

    @Override
    public boolean supports(String approverType) {
        return "DEPT".equals(approverType);
    }

    @Override
    public String getDescription(String approverType, String approverValue) {
        if (!StringUtils.hasText(approverValue)) {
            return "按部门";
        }
        try {
            DirectoryDeptVO dept = directoryService.getDept(UserContext.getTenantId(), Long.valueOf(approverValue.trim()));
            if (dept != null && StringUtils.hasText(dept.getDeptName())) {
                return dept.getDeptName() + " (全部门)";
            }
        } catch (Exception e) {
            log.warn("[DeptAssignStrategy] 查询部门失败: {}", e.getMessage());
        }
        return "按部门";
    }
}
