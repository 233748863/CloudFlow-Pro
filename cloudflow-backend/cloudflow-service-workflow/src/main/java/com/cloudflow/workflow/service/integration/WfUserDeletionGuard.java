package com.cloudflow.workflow.service.integration;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.security.UserDeletionGuard;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.workflow.domain.enums.InstanceStatus;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import java.util.ArrayList;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 用户删除前工作流引用守卫。
 */
@Component
@RequiredArgsConstructor
public class WfUserDeletionGuard implements UserDeletionGuard {

    private final WfTaskMapper taskMapper;
    private final WfInstanceMapper instanceMapper;

    @Override
    public List<String> findBlockingReferences(Long userId) {
        Long tenantId = TenantContext.getTenantId() != null ? TenantContext.getTenantId() : UserContext.getTenantId();
        long resolvedTenant = tenantId != null ? tenantId : 100000L;
        List<String> result = new ArrayList<>();
        long taskCount = taskMapper.countByAssigneeAndStatuses(resolvedTenant, userId, List.of("TODO", "SUSPENDED"));
        if (taskCount > 0L) {
            result.add("工作流待办任务 " + taskCount + " 条");
        }
        long instCount = instanceMapper.countByStartUserAndStatuses(resolvedTenant, userId, InstanceStatus.activeCodes());
        if (instCount > 0L) {
            result.add("工作流运行中实例 " + instCount + " 条");
        }
        return result;
    }
}
