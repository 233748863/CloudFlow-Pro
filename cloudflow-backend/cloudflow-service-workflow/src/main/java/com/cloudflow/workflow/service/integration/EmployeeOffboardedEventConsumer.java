package com.cloudflow.workflow.service.integration;

import com.cloudflow.common.core.event.EmployeeOffboardEvent;
import com.cloudflow.common.event.core.BusinessEventConsumer;
import com.cloudflow.common.event.core.BusinessEventEnvelope;
import com.cloudflow.workflow.domain.dsl.GovernanceContract;
import com.cloudflow.workflow.domain.entity.WfAlert;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.enums.AlertCategory;
import com.cloudflow.workflow.engine.governance.GovernancePolicy;
import com.cloudflow.workflow.mapper.WfAlertMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfTaskCandidateMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 员工离职 Outbox 事件统一消费者：停用候选人、标记发起人离职、非冻结待办交接或产生告警。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EmployeeOffboardedEventConsumer implements BusinessEventConsumer {

    private final ObjectMapper objectMapper;
    private final WfTaskCandidateMapper candidateMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfTaskMapper taskMapper;
    private final WfAlertMapper alertMapper;
    private final GovernancePolicy governancePolicy;
    private final WorkflowDirectoryService directoryService;
    private final WorkflowNotificationService notificationService;

    @Override
    public String eventType() {
        return "EMPLOYEE_OFFBOARDED";
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void consume(BusinessEventEnvelope envelope) throws Exception {
        EmployeeOffboardEvent event = objectMapper.readValue(envelope.getPayload(), EmployeeOffboardEvent.class);
        if (event.getUserId() == null) {
            return;
        }
        Long tenantId = envelope.getTenantId() != null ? envelope.getTenantId() : 100000L;
        Long userId = event.getUserId();
        Long successorId = event.getSuccessorUserId();

        candidateMapper.cancelPendingByUser(tenantId, userId);
        instanceMapper.markStarterLeft(tenantId, userId);

        List<WfTask> todos = taskMapper.selectTodoByAssignee(tenantId, userId);
        for (WfTask task : todos) {
            WfInstance inst = instanceMapper.selectByTenantAndId(tenantId, task.getInstanceId());
            GovernanceContract gov = inst != null ? governancePolicy.parse(inst.getGovernanceJson()) : new GovernanceContract();
            if (successorId != null && !governancePolicy.isNodeFrozen(gov, task.getNodeKey())
                    && !governancePolicy.isExcluded(gov, successorId)) {
                task.setAssigneeId(successorId);
                task.setAssigneeName(directoryService.getUserDisplayName(tenantId, successorId));
                task.setProxyUserId(null);
                task.setProxyUserName(null);
                taskMapper.updateById(task);
                notificationService.publishImCardSyncInTx(tenantId, "TASK_REASSIGNED",
                        task.getInstanceId(), task.getTaskId(), List.of(userId, successorId));
            } else {
                raiseOffboardAlert(tenantId, task, inst, event.getEmployeeName());
            }
        }
    }

    private void raiseOffboardAlert(Long tenantId, WfTask task, WfInstance inst, String empName) {
        String dedup = "OFFBOARD:" + task.getTaskId();
        if (alertMapper.selectByDedupKey(tenantId, dedup) != null) {
            return;
        }
        WfAlert alert = new WfAlert();
        alert.setTenantId(tenantId);
        alert.setAlertCategory(AlertCategory.ENGINE_ANOMALY.name());
        alert.setAlertCode("ASSIGNEE_OFFBOARDED");
        alert.setSeverity("CRITICAL");
        alert.setInstanceId(task.getInstanceId());
        alert.setTaskId(task.getTaskId());
        alert.setProcessKey(inst != null ? inst.getProcessKey() : null);
        alert.setProcessName(inst != null ? inst.getProcessName() : null);
        alert.setNodeKey(task.getNodeKey());
        alert.setNodeName(task.getNodeName());
        alert.setAssigneeId(task.getAssigneeId());
        alert.setAssigneeName(empName);
        alert.setSummary("待办处理人已离职且无法自动交接，需管理员人工改派");
        alert.setDedupKey(dedup);
        alert.setResolvedFlag(0);
        alert.setAlertTime(LocalDateTime.now());
        alertMapper.insert(alert);
    }
}
