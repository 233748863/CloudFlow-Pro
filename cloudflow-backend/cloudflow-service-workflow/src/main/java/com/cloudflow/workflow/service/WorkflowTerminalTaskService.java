package com.cloudflow.workflow.service;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.workflow.domain.WfProcessInstance;
import com.cloudflow.workflow.domain.WfTask;
import com.cloudflow.workflow.domain.enums.WfProcessStatus;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.TaskMonitorMapper;
import com.cloudflow.workflow.mapper.WfCountersignTaskMapper;
import com.cloudflow.workflow.mapper.WfProcessInstanceMapper;
import com.cloudflow.workflow.mapper.WfTaskAddSignMapper;
import com.cloudflow.workflow.mapper.WfTaskCandidateMapper;
import com.cloudflow.workflow.mapper.WfTaskDelegationMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.mapper.WfTaskReadMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class WorkflowTerminalTaskService {
    private final WfProcessInstanceMapper instances;
    private final WfTaskMapper tasks;
    private final WfTaskAddSignMapper addSigns;
    private final WfTaskDelegationMapper delegations;
    private final WfTaskCandidateMapper candidates;
    private final WfTaskReadMapper reads;
    private final WfCountersignTaskMapper countersigns;
    private final TaskMonitorMapper monitors;
    private final WfTaskSlaService slaService;

    @Audit(name = "结束流程并关闭未完成任务", highRisk = true)
    @Transactional(propagation = Propagation.MANDATORY)
    public void finish(WfProcessInstance instance, WfProcessStatus target) {
        if (!target.isTerminal() || instances.selectForExecution(instance.getTenantId(), instance.getInstanceId()) == null) {
            throw WorkflowException.invalidState("流程不存在或目标状态不是终态");
        }
        List<WfTask> remaining = tasks.selectInstanceForUpdate(instance.getTenantId(), instance.getInstanceId());
        int pendingGroups = addSigns.selectPendingForUpdate(instance.getTenantId(), instance.getInstanceId(), null).size();
        if (WfProcessStatus.isSuccess(target.getCode())) {
            if (!remaining.isEmpty() || pendingGroups != 0 || !WorkflowWaitState.list(instance, null).isEmpty()) {
                throw WorkflowException.invalidState("流程仍有未完成的任务、加签或等待，不能通过");
            }
            return;
        }
        LocalDateTime finishedAt = LocalDateTime.now();
        addSigns.cancelPendingByInstance(instance.getTenantId(), instance.getInstanceId(), finishedAt);
        delegations.cancelActiveByInstance(instance.getTenantId(), instance.getInstanceId(), finishedAt);
        candidates.cancelPendingByInstance(instance.getTenantId(), instance.getInstanceId());
        countersigns.finishVotingByInstance(
                instance.getTenantId(),
                instance.getInstanceId(),
                target == WfProcessStatus.REJECTED ? "REJECTED" : "TERMINATED",
                finishedAt);
        monitors.cancelOpenByInstance(instance.getTenantId(), instance.getInstanceId(), target.getCode(), finishedAt);
        for (WfTask task : remaining) {
            reads.deleteByTaskId(task.getTenantId(), task.getTaskId());
            slaService.cancelAfterCommit(task.getTaskId());
        }
        if (!remaining.isEmpty() && tasks.deleteByInstance(instance.getTenantId(), instance.getInstanceId()) != remaining.size()) {
            throw WorkflowException.invalidState("结束流程时任务已变更，请重新读取");
        }
    }
}
