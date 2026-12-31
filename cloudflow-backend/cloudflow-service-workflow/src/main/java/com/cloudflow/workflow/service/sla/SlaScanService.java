package com.cloudflow.workflow.service.sla;

import com.cloudflow.common.message.constant.MessageCategory;
import com.cloudflow.common.message.constant.MessageChannelType;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeRegistry;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfAlert;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfSlaEscalationRule;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.entity.WfTaskActionLog;
import com.cloudflow.workflow.domain.enums.ActionType;
import com.cloudflow.workflow.domain.enums.AlertCategory;
import com.cloudflow.workflow.domain.enums.InstanceStatus;
import com.cloudflow.workflow.domain.enums.TaskStatus;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.core.ExecutionEngine;
import com.cloudflow.workflow.engine.governance.GovernancePolicy;
import com.cloudflow.workflow.lock.InstanceLockManager;
import com.cloudflow.workflow.mapper.WfAlertMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfSlaEscalationRuleMapper;
import com.cloudflow.workflow.mapper.WfTaskActionLogMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.integration.WorkflowDirectoryService;
import com.cloudflow.workflow.service.integration.WorkflowNotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 分任务短事务 SLA 超时与多级升级链巡检服务（每任务独立实例锁 + 独立事务，防止单异常拖垮全租户）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SlaScanService {

    private final WfTaskMapper taskMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfSlaEscalationRuleMapper escalationRuleMapper;
    private final WfAlertMapper alertMapper;
    private final WfTaskActionLogMapper actionLogMapper;
    private final InstanceLockManager lockManager;
    private final TransactionTemplate transactionTemplate;
    private final ExecutionEngine executionEngine;
    private final GovernancePolicy governancePolicy;
    private final BusinessTypeRegistry businessTypeRegistry;
    private final WorkflowDirectoryService directoryService;
    private final WorkflowNotificationService notificationService;
    private final ObjectMapper objectMapper;

    public int scanDueTasks(int batchSize) {
        LocalDateTime now = LocalDateTime.now();
        List<WfTask> dueTasks = taskMapper.selectSlaDueTasks(now, Math.min(200, Math.max(10, batchSize)));
        int processed = 0;
        for (WfTask task : dueTasks) {
            try {
                lockManager.executeWithLock(task.getTenantId(), task.getInstanceId(), 3, 20, () -> {
                    transactionTemplate.executeWithoutResult(status -> processSingleTask(task.getTenantId(), task.getTaskId(), now));
                    return null;
                });
                processed++;
            } catch (Exception ex) {
                log.warn("[SlaScan] 单任务超时巡检失败 taskId={} err={}", task.getTaskId(), ex.getMessage());
            }
        }
        return processed;
    }

    private void processSingleTask(Long tenantId, String taskId, LocalDateTime now) {
        WfTask task = taskMapper.selectByTenantAndId(tenantId, taskId);
        if (task == null || !TaskStatus.TODO.name().equals(task.getStatus())) {
            return;
        }
        WfInstance inst = instanceMapper.selectByTenantAndId(tenantId, task.getInstanceId());
        if (inst == null || !InstanceStatus.RUNNING.name().equals(inst.getStatus())) {
            return;
        }
        ExecutionContext ctx = executionEngine.buildContext(inst, null, "SLA自动巡检", "任务超时处理");
        NodeDef node = ctx.getGraph().node(task.getNodeKey());
        NodeConfig cfg = node != null && node.getConfig() != null ? node.getConfig() : new NodeConfig();

        boolean isOverdue = task.getDueTime() != null && !now.isBefore(task.getDueTime());
        if (isOverdue && (task.getIsTimeout() == null || task.getIsTimeout() == 0)) {
            task.setIsTimeout(1);
            String timeoutAction = cfg.getSla() != null && cfg.getSla().getTimeoutAction() != null
                    ? cfg.getSla().getTimeoutAction() : "NOTIFY";
            if ("AUTO_PASS".equalsIgnoreCase(timeoutAction)) {
                task.setStatus(TaskStatus.COMPLETED.name());
                task.setCompleteTime(now);
                taskMapper.updateById(task);
                recordSystemAction(inst, task, ActionType.AUTO_PASS, "SLA超时按配置自动通过");
                executionEngine.advanceFromCompletedNode(ctx, task.getNodeKey(), null);
                return;
            }
            if ("AUTO_REJECT".equalsIgnoreCase(timeoutAction)) {
                task.setStatus(TaskStatus.REJECTED.name());
                task.setCompleteTime(now);
                taskMapper.updateById(task);
                recordSystemAction(inst, task, ActionType.AUTO_REJECT, "SLA超时按配置自动驳回");
                executionEngine.completeInstance(ctx, InstanceStatus.REJECTED, "SLA超时自动驳回", "SLA超时自动驳回");
                return;
            }
        }

        // 多级升级链判定
        String bizModule = resolveBusinessModule(inst.getBusinessType());
        long overdueMinutes = task.getDueTime() != null
                ? Math.max(0L, Duration.between(task.getDueTime(), now).toMinutes())
                : Math.max(0L, Duration.between(task.getCreateTime(), now).toMinutes());

        List<WfSlaEscalationRule> rules = escalationRuleMapper.selectEnabledByModule(tenantId, bizModule);
        int currentLevel = task.getSlaLevel() != null ? task.getSlaLevel() : 0;
        for (WfSlaEscalationRule rule : rules) {
            if (rule.getLevelNo() > currentLevel && overdueMinutes >= rule.getTimeoutMinutes()) {
                executeEscalation(inst, task, ctx, rule, bizModule, now);
                currentLevel = rule.getLevelNo();
                task.setSlaLevel(currentLevel);
                task.setIsTimeout(1);
            }
        }
        task.setNextCheckTime(now.plusMinutes(30));
        taskMapper.updateById(task);
    }

    private void executeEscalation(WfInstance inst, WfTask task, ExecutionContext ctx,
                                   WfSlaEscalationRule rule, String bizModule, LocalDateTime now) {
        String dedupKey = "SLA:" + task.getTaskId() + ":L" + rule.getLevelNo();
        if (alertMapper.selectByDedupKey(inst.getTenantId(), dedupKey) == null) {
            WfAlert alert = new WfAlert();
            alert.setTenantId(inst.getTenantId());
            alert.setAlertCategory(AlertCategory.SLA_TIMEOUT.name());
            alert.setAlertCode("TASK_TIMEOUT_L" + rule.getLevelNo());
            alert.setSeverity(rule.getLevelNo() >= 3 ? "CRITICAL" : "WARN");
            alert.setInstanceId(inst.getInstanceId());
            alert.setTaskId(task.getTaskId());
            alert.setProcessKey(inst.getProcessKey());
            alert.setProcessName(inst.getProcessName());
            alert.setNodeKey(task.getNodeKey());
            alert.setNodeName(task.getNodeName());
            alert.setBusinessModule(bizModule);
            alert.setBusinessType(inst.getBusinessType());
            alert.setBusinessId(inst.getBusinessId());
            alert.setAssigneeId(task.getAssigneeId());
            alert.setAssigneeName(task.getAssigneeName());
            alert.setLevelNo(rule.getLevelNo());
            alert.setSummary("任务「" + task.getNodeName() + "」触发 L" + rule.getLevelNo() + " 超时升级（当前处理人：" + task.getAssigneeName() + "）");
            alert.setDedupKey(dedupKey);
            alert.setResolvedFlag(0);
            alert.setAlertTime(now);
            try {
                Map<String, Object> diag = new LinkedHashMap<>();
                diag.put("id", "sla_" + task.getTaskId());
                diag.put("label", "审批节点超时未处理 (L" + rule.getLevelNo() + ")");
                diag.put("severity", alert.getSeverity());
                diag.put("detail", "任务已停留超过升级阈值 " + rule.getTimeoutMinutes() + " 分钟，执行动作：" + rule.getActionType());
                diag.put("suggestedAction", "可一键催办处理人或执行管理员改派");
                alert.setDiagnosticJson(objectMapper.writeValueAsString(diag));
            } catch (Exception ignored) {
            }
            alertMapper.insert(alert);
        }

        recordSystemAction(inst, task, ActionType.SYSTEM_REMIND, "触发 L" + rule.getLevelNo() + " SLA 升级提醒");

        if ("REASSIGN".equalsIgnoreCase(rule.getActionType())
                && !governancePolicy.isNodeFrozen(ctx.getGovernance(), task.getNodeKey())
                && rule.getActionTarget() != null && rule.getActionTarget().startsWith("USER:")) {
            try {
                Long newAssignee = Long.parseLong(rule.getActionTarget().substring(5).trim());
                if (!governancePolicy.isExcluded(ctx.getGovernance(), newAssignee)) {
                    Long oldAssignee = task.getAssigneeId();
                    task.setAssigneeId(newAssignee);
                    task.setAssigneeName(directoryService.getUserDisplayName(inst.getTenantId(), newAssignee));
                    recordSystemAction(inst, task, ActionType.ESCALATE_REASSIGN, "L" + rule.getLevelNo() + " 超时自动改派");
                    notificationService.publishImCardSyncInTx(inst.getTenantId(), "TASK_REASSIGNED",
                            inst.getInstanceId(), task.getTaskId(), List.of(oldAssignee, newAssignee));
                }
            } catch (NumberFormatException ignored) {
            }
        } else if (task.getAssigneeId() != null) {
            notificationService.sendInAppNotification(
                    inst.getTenantId(), List.of(task.getAssigneeId()),
                    "审批超时升级提醒(L" + rule.getLevelNo() + ")：" + inst.getTitle(),
                    "您的待办节点「" + task.getNodeName() + "」已超时，请尽快处理",
                    MessageCategory.BIZ_REMINDER, inst.getInstanceId(),
                    "/workflow/task/" + task.getTaskId(), List.of(MessageChannelType.INTERNAL));
        }
    }

    private void recordSystemAction(WfInstance inst, WfTask task, ActionType type, String comment) {
        WfTaskActionLog log = new WfTaskActionLog();
        log.setActionId("act_" + UUID.randomUUID().toString().replace("-", ""));
        log.setTenantId(inst.getTenantId());
        log.setInstanceId(inst.getInstanceId());
        log.setTaskId(task.getTaskId());
        log.setNodeKey(task.getNodeKey());
        log.setNodeName(task.getNodeName());
        log.setActionType(type.name());
        log.setOperatorName("SLA巡检引擎");
        log.setComment(comment);
        log.setVerifiedMode("NONE");
        log.setSourceChannel("SYSTEM");
        log.setCreateTime(LocalDateTime.now());
        actionLogMapper.insert(log);
    }

    private String resolveBusinessModule(String businessType) {
        if (businessType == null || businessType.isBlank()) {
            return "WORKFLOW";
        }
        BusinessTypeDef def = businessTypeRegistry.find(businessType).orElse(null);
        return def != null && def.getModule() != null ? def.getModule().toUpperCase(Locale.ROOT) : "WORKFLOW";
    }
}
