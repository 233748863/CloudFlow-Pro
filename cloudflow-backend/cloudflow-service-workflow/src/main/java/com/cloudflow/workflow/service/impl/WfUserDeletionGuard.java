package com.cloudflow.workflow.service.impl;

import com.cloudflow.common.core.security.UserDeletionGuard;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.WfTask;
import com.cloudflow.workflow.mapper.WfProcessInstanceMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
@RequiredArgsConstructor
public class WfUserDeletionGuard implements UserDeletionGuard {

    private final WfTaskMapper wfTaskMapper;
    private final WfProcessInstanceMapper wfProcessInstanceMapper;

    @Override
    public List<String> findBlockingReferences(Long userId) {
        List<String> result = new ArrayList<>();
        long taskCount = wfTaskMapper.countByAssigneeAndStatuses(
                userId, List.of("TODO", "PENDING", "CLAIMED"));
        if (taskCount > 0L) {
            result.add("工作流待办任务 " + taskCount + " 条");
        }
        long instanceCount = wfProcessInstanceMapper.countByStartUserAndStatuses(
                userId, com.cloudflow.workflow.domain.enums.WfProcessStatus.activeCodes());
        if (instanceCount > 0L) {
            result.add("工作流运行中实例 " + instanceCount + " 条");
        }
        return result;
    }
}
