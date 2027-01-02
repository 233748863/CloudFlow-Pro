package com.cloudflow.workflow.service.approval;

import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.message.constant.MessageCategory;
import com.cloudflow.common.message.constant.MessageChannelType;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeActionsConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.BatchApproveReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.CommentCreateReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.CopyReadReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.InstanceControlReq;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.TaskActionReq;
import com.cloudflow.workflow.domain.entity.WfFormVersion;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.entity.WfTaskActionLog;
import com.cloudflow.workflow.domain.enums.ActionType;
import com.cloudflow.workflow.domain.enums.InstanceStatus;
import com.cloudflow.workflow.domain.enums.RejectStrategy;
import com.cloudflow.workflow.domain.enums.SignMode;
import com.cloudflow.workflow.domain.enums.TaskKind;
import com.cloudflow.workflow.domain.enums.TaskStatus;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.ActionResultVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.BatchActionResultVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.FieldPermissionVO;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.core.ExecutionEngine;
import com.cloudflow.workflow.engine.core.InstanceStateMachine;
import com.cloudflow.workflow.engine.countersign.CountersignEngine;
import com.cloudflow.workflow.engine.countersign.CountersignEngine.VoteOutcome;
import com.cloudflow.workflow.engine.executor.ApprovalNodeExecutor;
import com.cloudflow.workflow.engine.governance.GovernancePolicy;
import com.cloudflow.workflow.engine.rewind.RewindPlanner;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.lock.InstanceLockManager;
import com.cloudflow.workflow.mapper.WfCopyRecordMapper;
import com.cloudflow.workflow.mapper.WfFormVersionMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfNodeExecutionMapper;
import com.cloudflow.workflow.mapper.WfTaskActionLogMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.form.FormPermissionProjector;
import com.cloudflow.workflow.service.form.FormSchemaValidator;
import com.cloudflow.workflow.service.integration.WorkflowAuditService;
import com.cloudflow.workflow.service.integration.WorkflowDirectoryService;
import com.cloudflow.workflow.service.integration.WorkflowNotificationService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 审批与经办全动作执行服务（所有修改动作恒定先取分布式实例锁再开短事务，全面保障并发一致性与 IM 卡片同步）。
 */
@Service
@RequiredArgsConstructor
public class TaskActionService {

    private final InstanceLockManager lockManager;
    private final TransactionTemplate transactionTemplate;
    private final ExecutionEngine executionEngine;
    private final InstanceStateMachine stateMachine;
    private final CountersignEngine countersignEngine;
    private final RewindPlanner rewindPlanner;
    private final GovernancePolicy governancePolicy;
    private final ApprovalNodeExecutor approvalNodeExecutor;
    private final SecondaryVerifyService secondaryVerifyService;
    private final FormSchemaValidator formSchemaValidator;
    private final FormPermissionProjector permissionProjector;
    private final WorkflowDirectoryService directoryService;
    private final WorkflowNotificationService notificationService;
    private final WorkflowAuditService auditService;
    private final WfTaskMapper taskMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfFormVersionMapper formVersionMapper;
    private final WfNodeExecutionMapper nodeExecutionMapper;
    private final WfTaskActionLogMapper actionLogMapper;
    private final WfCopyRecordMapper copyRecordMapper;
    private final ObjectMapper objectMapper;

    public ActionResultVO approve(Long tenantId, Long userId, String taskId, TaskActionReq req) {
        return executeOnTask(tenantId, userId, taskId, (task, ctx) -> {
            assertAssigneeOrProxy(task, userId, ctx);
            NodeDef node = ctx.getGraph().node(task.getNodeKey());
            NodeConfig cfg = node != null && node.getConfig() != null ? node.getConfig() : new NodeConfig();
            if (cfg.getActions() != null && Boolean.TRUE.equals(cfg.getActions().getCommentRequiredOnApprove())
                    && (req == null || req.getComment() == null || req.getComment().isBlank())) {
                throw WorkflowException.validationError("当前审批节点要求填写审批意见");
            }
            String verifiedMode = secondaryVerifyService.verifyForHighSensitiveNode(
                    tenantId, userId, cfg.getVerification(), req);
            Map<String, Object> beforeForm = new LinkedHashMap<>(ctx.getFormData());
            Map<String, Object> delta = mergeWritableFormData(ctx, task.getNodeKey(), req != null ? req.getFormData() : null);

            completeSingleTask(task, TaskStatus.COMPLETED);
            ActionType actionType = TaskKind.CONSULT.name().equals(task.getTaskKind())
                    ? ActionType.CONSULT_RETURN : ActionType.APPROVE;
            recordTaskAction(ctx.getInstance(), task, actionType, userId, req, verifiedMode, delta);
            notificationService.publishImCardSyncInTx(tenantId, "TASK_COMPLETED", task.getInstanceId(), task.getTaskId(),
                    List.of(task.getAssigneeId()));

            if (TaskKind.CONSULT.name().equals(task.getTaskKind()) && task.getParentTaskId() != null) {
                WfTask parent = taskMapper.selectByTenantAndId(tenantId, task.getParentTaskId());
                if (parent != null && TaskStatus.SUSPENDED.name().equals(parent.getStatus())) {
                    parent.setStatus(TaskStatus.TODO.name());
                    taskMapper.updateById(parent);
                }
                executionEngine.refreshInstanceActiveNodes(ctx);
                return resultOf(ctx.getInstance(), task.getTaskId(), "已回复征询意见");
            }

            // 前加签任务完成：仅当挂靠同一父任务的全部前加签均完成后唤醒原审批人，严禁跳过原审批人直接推进节点
            if (TaskKind.ADD_SIGN.name().equals(task.getTaskKind()) && task.getParentTaskId() != null) {
                List<WfTask> nodeTodos = taskMapper.selectTodoByInstanceAndNode(tenantId, task.getInstanceId(), task.getNodeKey());
                boolean hasRemainingBeforeAddSign = false;
                for (WfTask todo : nodeTodos) {
                    if (task.getParentTaskId().equals(todo.getParentTaskId())) {
                        hasRemainingBeforeAddSign = true;
                        break;
                    }
                }
                if (!hasRemainingBeforeAddSign) {
                    WfTask parent = taskMapper.selectByTenantAndId(tenantId, task.getParentTaskId());
                    if (parent != null && TaskStatus.SUSPENDED.name().equals(parent.getStatus())) {
                        parent.setStatus(TaskStatus.TODO.name());
                        taskMapper.updateById(parent);
                    }
                }
                executionEngine.refreshInstanceActiveNodes(ctx);
                return resultOf(ctx.getInstance(), task.getTaskId(),
                        hasRemainingBeforeAddSign ? "前加签意见已提交，等待其余加签人处理" : "前加签已完成，已退回原审批人继续审批");
            }

            // 处理会签分组裁决
            if (task.getCountersignGroupId() != null && !task.getCountersignGroupId().isBlank()) {
                VoteOutcome voteOutcome = countersignEngine.recordVote(task, true, req != null ? req.getComment() : null);
                if ("VOTING".equals(voteOutcome.groupStatus())) {
                    if (voteOutcome.nextSequentialAssigneeId() != null && node != null) {
                        approvalNodeExecutor.createTasks(ctx, node, null, cfg, TaskKind.COUNTERSIGN,
                                SignMode.SEQUENTIAL, task.getCountersignGroupId(), List.of(voteOutcome.nextSequentialAssigneeId()));
                    }
                    executionEngine.refreshInstanceActiveNodes(ctx);
                    return resultOf(ctx.getInstance(), task.getTaskId(), "会签表决已记录，等待其他审批人");
                }
                if ("REJECTED".equals(voteOutcome.groupStatus())) {
                    executionEngine.completeInstance(ctx, InstanceStatus.REJECTED, req != null ? req.getComment() : "会签未通过", "会签未达到通过阈值");
                    return resultOf(ctx.getInstance(), task.getTaskId(), "会签未通过，流程已驳回");
                }
            }

            // 若当前仍有同节点前加签/并行加签待办未完，等待其完成
            List<WfTask> remainingNodeTasks = taskMapper.selectTodoByInstanceAndNode(tenantId, task.getInstanceId(), task.getNodeKey());
            if (!remainingNodeTasks.isEmpty()) {
                executionEngine.refreshInstanceActiveNodes(ctx);
                return resultOf(ctx.getInstance(), task.getTaskId(), "审批意见已提交，等待同节点其他任务完成");
            }

            // 退回重审直返当前节点：若关键路由字段被修改且节点开启重算，则清除直返锚点按新条件重算分支
            String directReturnNode = resolveDirectReturnNode(ctx, beforeForm);
            executionEngine.advanceFromCompletedNode(ctx, task.getNodeKey(), directReturnNode);
            return resultOf(ctx.getInstance(), task.getTaskId(), "审批同意成功");
        });
    }

    public ActionResultVO completeHandling(Long tenantId, Long userId, String taskId, TaskActionReq req) {
        return executeOnTask(tenantId, userId, taskId, (task, ctx) -> {
            assertAssigneeOrProxy(task, userId, ctx);
            if (!TaskKind.HANDLING.name().equals(task.getTaskKind())) {
                throw WorkflowException.invalidState("当前任务不是经办办理任务");
            }
            NodeDef node = ctx.getGraph().node(task.getNodeKey());
            NodeConfig cfg = node != null && node.getConfig() != null ? node.getConfig() : new NodeConfig();
            Map<String, Object> delta = mergeWritableFormData(ctx, task.getNodeKey(), req != null ? req.getFormData() : null);

            if (cfg.getRequiredFields() != null) {
                for (String reqField : cfg.getRequiredFields()) {
                    Object val = ctx.getFormData().get(reqField);
                    if (val == null || String.valueOf(val).isBlank()) {
                        throw WorkflowException.validationError("经办办理必填字段未填写: " + reqField);
                    }
                }
            }
            if (Boolean.TRUE.equals(cfg.getRequireSignature())
                    && (req == null || req.getSignatureFileId() == null || req.getSignatureFileId().isBlank())) {
                throw WorkflowException.validationError("经办办理要求手写签收确认");
            }

            completeSingleTask(task, TaskStatus.COMPLETED);
            recordTaskAction(ctx.getInstance(), task, ActionType.COMPLETE_HANDLING, userId, req, "NONE", delta);
            notificationService.publishImCardSyncInTx(tenantId, "TASK_COMPLETED", task.getInstanceId(), task.getTaskId(),
                    List.of(task.getAssigneeId()));
            executionEngine.advanceFromCompletedNode(ctx, task.getNodeKey(), null);
            return resultOf(ctx.getInstance(), task.getTaskId(), "办理提交成功");
        });
    }

    public ActionResultVO reject(Long tenantId, Long userId, String taskId, TaskActionReq req) {
        return executeOnTask(tenantId, userId, taskId, (task, ctx) -> {
            assertAssigneeOrProxy(task, userId, ctx);
            String comment = req != null ? req.getComment() : null;
            if (comment == null || comment.isBlank()) {
                throw WorkflowException.validationError("驳回操作必须填写审批理由");
            }
            RejectStrategy strategy = RejectStrategy.parseOrDefault(
                    req.getRejectStrategy(), RejectStrategy.TERMINATE);

            completeSingleTask(task, TaskStatus.REJECTED);
            ActionType logType = strategy == RejectStrategy.TERMINATE ? ActionType.REJECT : ActionType.REJECT_JUMP;
            recordTaskAction(ctx.getInstance(), task, logType, userId, req, "NONE", Map.of());
            notificationService.publishImCardSyncInTx(tenantId, "TASK_REJECTED", task.getInstanceId(), task.getTaskId(),
                    List.of(task.getAssigneeId()));

            // 会签分组内驳回须经由 CountersignEngine 裁决，避免单人驳回击穿或签/比例签/权重签
            if (task.getCountersignGroupId() != null && !task.getCountersignGroupId().isBlank()) {
                VoteOutcome voteOutcome = countersignEngine.recordVote(task, false, comment);
                if ("VOTING".equals(voteOutcome.groupStatus())) {
                    executionEngine.refreshInstanceActiveNodes(ctx);
                    return resultOf(ctx.getInstance(), task.getTaskId(), "已记录反对表决，等待其他会签成员表决");
                }
                if ("PASSED".equals(voteOutcome.groupStatus())) {
                    executionEngine.advanceFromCompletedNode(ctx, task.getNodeKey(), null);
                    return resultOf(ctx.getInstance(), task.getTaskId(), "会签已满足通过条件，流程继续推进");
                }
            }

            if (strategy == RejectStrategy.TERMINATE) {
                executionEngine.completeInstance(ctx, InstanceStatus.REJECTED, comment, comment);
                return resultOf(ctx.getInstance(), task.getTaskId(), "已驳回并终止流程");
            }

            // 退回指定历史节点 / 上一节点 / 发起人 / 直返当前节点
            List<WfNodeExecution> executions = nodeExecutionMapper.selectByInstanceId(tenantId, task.getInstanceId());
            String targetKey = rewindPlanner.resolveTargetNodeKey(
                    strategy, task.getNodeKey(), req.getTargetNodeKey(), ctx.getGraph(), executions);

            taskMapper.cancelAllTodoByInstance(tenantId, task.getInstanceId(), LocalDateTime.now());
            if (strategy == RejectStrategy.RETURN_TO_CURRENT) {
                ctx.getEngineState().put("directReturnNodeKey", task.getNodeKey());
            } else {
                ctx.getEngineState().remove("directReturnNodeKey");
            }

            NodeDef targetNode = ctx.getGraph().node(targetKey);
            if (targetNode != null && "START".equalsIgnoreCase(targetNode.getType())) {
                // 退回发起人：生成发给发起人的待重新提交任务
                NodeDef virtualReSubmit = new NodeDef();
                virtualReSubmit.setId(targetNode.getId());
                virtualReSubmit.setTitle("退回修改重提");
                virtualReSubmit.setType("APPROVAL");
                approvalNodeExecutor.createTasks(ctx, virtualReSubmit, null, new NodeConfig(),
                        TaskKind.NORMAL, SignMode.SINGLE, null, List.of(ctx.getInstance().getStartUserId()));
                executionEngine.refreshInstanceActiveNodes(ctx);
            } else if (targetKey != null) {
                executionEngine.enterNode(ctx, targetKey, "rewind:" + task.getNodeKey());
            }
            return resultOf(ctx.getInstance(), task.getTaskId(), "已退回至目标节点");
        });
    }

    public ActionResultVO transfer(Long tenantId, Long userId, String taskId, TaskActionReq req) {
        if (req == null || req.getTargetUserId() == null) {
            throw WorkflowException.validationError("请选择转办目标成员");
        }
        return executeOnTask(tenantId, userId, taskId, (task, ctx) -> {
            assertAssigneeOrProxy(task, userId, ctx);
            governancePolicy.assertNotExcluded(ctx.getGovernance(), req.getTargetUserId(), "转办接收");
            if (governancePolicy.isNodeFrozen(ctx.getGovernance(), task.getNodeKey())) {
                throw WorkflowException.permissionDenied("当前节点审批人已服务端冻结，禁止转办");
            }
            Long oldAssignee = task.getAssigneeId();
            task.setAssigneeId(req.getTargetUserId());
            task.setAssigneeName(directoryService.getUserDisplayName(tenantId, req.getTargetUserId()));
            task.setProxyUserId(null);
            task.setProxyUserName(null);
            task.setAgentRuleId(null);
            taskMapper.updateById(task);

            recordTaskAction(ctx.getInstance(), task, ActionType.TRANSFER, userId, req, "NONE", Map.of());
            List<Long> affected = List.of(oldAssignee, req.getTargetUserId());
            notificationService.publishImCardSyncInTx(tenantId, "TASK_TRANSFERRED", task.getInstanceId(), task.getTaskId(), affected);
            notificationService.pushTaskChangedWs(affected, task.getInstanceId(), task.getTaskId(), "TRANSFER",
                    ctx.getInstance().getBusinessType(), ctx.getInstance().getBusinessId());
            return resultOf(ctx.getInstance(), task.getTaskId(), "转办成功");
        });
    }

    public ActionResultVO consult(Long tenantId, Long userId, String taskId, TaskActionReq req) {
        if (req == null || req.getTargetUserId() == null) {
            throw WorkflowException.validationError("请选择征询成员");
        }
        return executeOnTask(tenantId, userId, taskId, (task, ctx) -> {
            assertAssigneeOrProxy(task, userId, ctx);
            governancePolicy.assertNotExcluded(ctx.getGovernance(), req.getTargetUserId(), "委派征询");
            task.setStatus(TaskStatus.SUSPENDED.name());
            taskMapper.updateById(task);

            NodeDef node = ctx.getGraph().node(task.getNodeKey());
            List<WfTask> created = approvalNodeExecutor.createTasks(ctx, node, null, new NodeConfig(),
                    TaskKind.CONSULT, SignMode.SINGLE, null, List.of(req.getTargetUserId()));
            if (!created.isEmpty()) {
                WfTask child = created.get(0);
                child.setParentTaskId(task.getTaskId());
                taskMapper.updateById(child);
            }
            recordTaskAction(ctx.getInstance(), task, ActionType.CONSULT, userId, req, "NONE", Map.of());
            return resultOf(ctx.getInstance(), task.getTaskId(), "已委派征询，待对方回复后自动回到您的待办");
        });
    }

    public ActionResultVO addSign(Long tenantId, Long userId, String taskId, TaskActionReq req) {
        if (req == null || req.getTargetUserIds() == null || req.getTargetUserIds().isEmpty()) {
            throw WorkflowException.validationError("请至少选择一名加签成员");
        }
        return executeOnTask(tenantId, userId, taskId, (task, ctx) -> {
            assertAssigneeOrProxy(task, userId, ctx);
            for (Long targetUid : req.getTargetUserIds()) {
                governancePolicy.assertNotExcluded(ctx.getGovernance(), targetUid, "加签");
            }
            NodeDef node = ctx.getGraph().node(task.getNodeKey());
            boolean isBefore = "BEFORE".equalsIgnoreCase(req.getAddSignType());
            boolean isAfter = "AFTER".equalsIgnoreCase(req.getAddSignType());
            String childGroupId = isBefore ? null : task.getCountersignGroupId();
            List<WfTask> created = approvalNodeExecutor.createTasks(ctx, node, null, new NodeConfig(),
                    TaskKind.ADD_SIGN, SignMode.ALL, childGroupId, req.getTargetUserIds());
            if (isBefore) {
                task.setStatus(TaskStatus.SUSPENDED.name());
                taskMapper.updateById(task);
                for (WfTask child : created) {
                    child.setParentTaskId(task.getTaskId());
                    taskMapper.updateById(child);
                }
            } else if (isAfter) {
                completeSingleTask(task, TaskStatus.COMPLETED);
                notificationService.publishImCardSyncInTx(tenantId, "TASK_COMPLETED", task.getInstanceId(), task.getTaskId(),
                        List.of(task.getAssigneeId()));
            }
            executionEngine.refreshInstanceActiveNodes(ctx);
            recordTaskAction(ctx.getInstance(), task, ActionType.ADD_SIGN, userId, req, "NONE", Map.of());
            return resultOf(ctx.getInstance(), task.getTaskId(), "加签成功");
        });
    }

    @Audit(name = "审批任务减签", spel = "#taskId", highRisk = true)
    public ActionResultVO removeSign(Long tenantId, Long userId, String taskId, TaskActionReq req) {
        if (req == null || req.getTargetUserIds() == null || req.getTargetUserIds().isEmpty()) {
            throw WorkflowException.validationError("请选择需要减签的成员");
        }
        return executeOnTask(tenantId, userId, taskId, (task, ctx) -> {
            assertAssigneeOrProxy(task, userId, ctx);
            List<WfTask> todos = taskMapper.selectTodoByInstanceAndNode(tenantId, task.getInstanceId(), task.getNodeKey());
            List<Long> removedUserIds = new java.util.ArrayList<>();
            for (WfTask todo : todos) {
                if (req.getTargetUserIds().contains(todo.getAssigneeId()) && !todo.getTaskId().equals(task.getTaskId())) {
                    todo.setStatus(TaskStatus.CANCELLED.name());
                    todo.setCompleteTime(LocalDateTime.now());
                    taskMapper.updateById(todo);
                    removedUserIds.add(todo.getAssigneeId());
                }
            }
            recordTaskAction(ctx.getInstance(), task, ActionType.REMOVE_SIGN, userId, req, "NONE", Map.of());
            if (!removedUserIds.isEmpty() && task.getCountersignGroupId() != null && !task.getCountersignGroupId().isBlank()) {
                VoteOutcome outcome = countersignEngine.removeVoters(tenantId, task.getCountersignGroupId(), removedUserIds);
                if ("PASSED".equals(outcome.groupStatus())) {
                    executionEngine.advanceFromCompletedNode(ctx, task.getNodeKey(), null);
                    return resultOf(ctx.getInstance(), task.getTaskId(), "已减签 " + removedUserIds.size() + " 人，会签达到通过条件自动推进");
                }
                if ("REJECTED".equals(outcome.groupStatus())) {
                    executionEngine.completeInstance(ctx, InstanceStatus.REJECTED, "减签后会签未达通过阈值", "减签后会签未通过");
                    return resultOf(ctx.getInstance(), task.getTaskId(), "已减签 " + removedUserIds.size() + " 人，会签未通过");
                }
            }
            executionEngine.refreshInstanceActiveNodes(ctx);
            return resultOf(ctx.getInstance(), task.getTaskId(), "已减签 " + removedUserIds.size() + " 人");
        });
    }

    public ActionResultVO urge(Long tenantId, Long userId, String taskId, TaskActionReq req) {
        WfTask task = taskMapper.selectByTenantAndId(tenantId, taskId);
        if (task == null || !"TODO".equals(task.getStatus())) {
            throw WorkflowException.invalidState("仅运行中的待办任务支持催办");
        }
        WfTaskActionLog lastUrge = actionLogMapper.selectLatestByTaskAndType(tenantId, taskId, ActionType.URGE.name());
        if (lastUrge != null && lastUrge.getCreateTime() != null
                && Duration.between(lastUrge.getCreateTime(), LocalDateTime.now()).toMinutes() < 30L) {
            throw WorkflowException.conflict("距离上次催办不足 30 分钟，请稍后再催");
        }
        WfInstance inst = instanceMapper.selectByTenantAndId(tenantId, task.getInstanceId());
        recordTaskAction(inst, task, ActionType.URGE, userId, req, "NONE", Map.of());
        Long target = task.getProxyUserId() != null ? task.getProxyUserId() : task.getAssigneeId();
        notificationService.sendInAppNotification(
                tenantId, List.of(target),
                "审批催办提醒：" + inst.getTitle(),
                "发起人催办节点「" + task.getNodeName() + "」" + (req != null && req.getComment() != null ? "：" + req.getComment() : ""),
                MessageCategory.BIZ_REMINDER, inst.getInstanceId(),
                "/workflow/task/" + task.getTaskId(), List.of(MessageChannelType.INTERNAL));
        return resultOf(inst, taskId, "催办提醒已发送");
    }

    public BatchActionResultVO batchApprove(Long tenantId, Long userId, BatchApproveReq req) {
        BatchActionResultVO batch = new BatchActionResultVO();
        if (req == null || req.getTaskIds() == null || req.getTaskIds().isEmpty()) {
            return batch;
        }
        batch.setTotal(req.getTaskIds().size());
        for (String tid : req.getTaskIds()) {
            try {
                TaskActionReq single = new TaskActionReq();
                single.setComment(req.getComment() != null ? req.getComment() : "批量审批同意");
                single.setSignatureFileId(req.getSignatureFileId());
                approve(tenantId, userId, tid, single);
                batch.setSuccessCount(batch.getSuccessCount() + 1);
            } catch (Exception ex) {
                batch.setFailedCount(batch.getFailedCount() + 1);
                batch.getFailedTaskIds().add(tid);
                batch.getErrors().add(tid + ": " + ex.getMessage());
            }
        }
        return batch;
    }

    public ActionResultVO withdraw(Long tenantId, Long userId, String instanceId, InstanceControlReq req) {
        return executeOnInstance(tenantId, instanceId, () -> {
            WfInstance inst = requireInstance(tenantId, instanceId);
            if (!Objects.equals(inst.getStartUserId(), userId)) {
                throw WorkflowException.permissionDenied("仅流程发起人可以撤回该申请");
            }
            String reason = req != null && req.getReason() != null && !req.getReason().isBlank()
                    ? req.getReason() : "发起人主动撤回";
            String opName = directoryService.getUserDisplayName(tenantId, userId);
            ExecutionContext ctx = executionEngine.buildContext(inst, userId, opName, reason);
            executionEngine.completeInstance(ctx, InstanceStatus.WITHDRAWN, reason, reason);
            recordInstanceAction(inst, ActionType.WITHDRAW, userId, opName, reason, null);
            return resultOf(inst, null, "流程已撤回并同步通知关联业务模块释放资源");
        });
    }

    @Audit(name = "强制终止流程实例", spel = "#instanceId", highRisk = true)
    public ActionResultVO terminate(Long tenantId, Long userId, String instanceId, InstanceControlReq req) {
        return executeOnInstance(tenantId, instanceId, () -> {
            WfInstance inst = requireInstance(tenantId, instanceId);
            String reason = req != null && req.getReason() != null && !req.getReason().isBlank()
                    ? req.getReason() : "管理员强制终止";
            String opName = directoryService.getUserDisplayName(tenantId, userId);
            ExecutionContext ctx = executionEngine.buildContext(inst, userId, opName, reason);
            executionEngine.completeInstance(ctx, InstanceStatus.TERMINATED, reason, reason);
            recordInstanceAction(inst, ActionType.TERMINATE, userId, opName, reason, null);
            auditService.record("INSTANCE_TERMINATE", "INSTANCE", instanceId, inst.getTitle(), reason, Map.of("processNo", inst.getProcessNo()));
            return resultOf(inst, null, "流程已强制终止");
        });
    }

    public ActionResultVO pause(Long tenantId, Long userId, String instanceId, InstanceControlReq req) {
        return executeOnInstance(tenantId, instanceId, () -> {
            WfInstance inst = requireInstance(tenantId, instanceId);
            stateMachine.assertTransition(inst.getStatus(), InstanceStatus.PAUSED);
            inst.setStatus(InstanceStatus.PAUSED.name());
            instanceMapper.updateById(inst);
            taskMapper.suspendTodoByInstance(tenantId, instanceId);
            String opName = directoryService.getUserDisplayName(tenantId, userId);
            String reason = req != null && req.getReason() != null ? req.getReason() : "管理员挂起";
            recordInstanceAction(inst, ActionType.PAUSE, userId, opName, reason, null);
            auditService.record("INSTANCE_PAUSE", "INSTANCE", instanceId, inst.getTitle(), reason, null);
            return resultOf(inst, null, "流程已挂起");
        });
    }

    public ActionResultVO resume(Long tenantId, Long userId, String instanceId, InstanceControlReq req) {
        return executeOnInstance(tenantId, instanceId, () -> {
            WfInstance inst = requireInstance(tenantId, instanceId);
            stateMachine.assertTransition(inst.getStatus(), InstanceStatus.RUNNING);
            inst.setStatus(InstanceStatus.RUNNING.name());
            instanceMapper.updateById(inst);
            taskMapper.resumeSuspendedByInstance(tenantId, instanceId);
            String opName = directoryService.getUserDisplayName(tenantId, userId);
            String reason = req != null && req.getReason() != null ? req.getReason() : "管理员恢复运行";
            recordInstanceAction(inst, ActionType.RESUME, userId, opName, reason, null);
            auditService.record("INSTANCE_RESUME", "INSTANCE", instanceId, inst.getTitle(), reason, null);
            return resultOf(inst, null, "流程已恢复运行");
        });
    }

    public void addComment(Long tenantId, Long userId, String instanceId, CommentCreateReq req) {
        if (req == null || req.getContent() == null || req.getContent().isBlank()) {
            throw WorkflowException.validationError("评论内容不能为空");
        }
        WfInstance inst = requireInstance(tenantId, instanceId);
        String opName = directoryService.getUserDisplayName(tenantId, userId);
        recordInstanceAction(inst, ActionType.COMMENT, userId, opName, req.getContent().trim(), req.getMentionUserIds());
        if (req.getMentionUserIds() != null && !req.getMentionUserIds().isEmpty()) {
            notificationService.sendInAppNotification(
                    tenantId, req.getMentionUserIds(),
                    "审批讨论 @了您：" + inst.getTitle(),
                    opName + " 评论：" + req.getContent().trim(),
                    MessageCategory.BIZ_REMINDER, instanceId,
                    "/workflow/tasks?instanceId=" + instanceId, List.of(MessageChannelType.INTERNAL));
        }
    }

    public void markCopyRead(Long tenantId, Long userId, CopyReadReq req) {
        LocalDateTime now = LocalDateTime.now();
        if (req != null && Boolean.TRUE.equals(req.getMarkAll())) {
            copyRecordMapper.markAllRead(tenantId, userId, now);
            return;
        }
        if (req != null && req.getCopyIds() != null && !req.getCopyIds().isEmpty()) {
            copyRecordMapper.markReadByIds(tenantId, userId, req.getCopyIds(), now);
        }
    }

    private ActionResultVO executeOnTask(Long tenantId, Long userId, String taskId, TaskWork work) {
        WfTask probe = taskMapper.selectByTenantAndId(tenantId, taskId);
        if (probe == null) {
            throw WorkflowException.notFound("审批任务不存在: " + taskId);
        }
        return lockManager.executeWithLock(tenantId, probe.getInstanceId(), 10, 30, () ->
                transactionTemplate.execute(status -> {
                    WfTask task = taskMapper.selectByTenantAndId(tenantId, taskId);
                    if (task == null || !TaskStatus.TODO.name().equals(task.getStatus())) {
                        throw WorkflowException.invalidState("该任务已被处理或已失效，请刷新列表");
                    }
                    WfInstance inst = requireInstance(tenantId, task.getInstanceId());
                    if (!InstanceStatus.RUNNING.name().equals(inst.getStatus())) {
                        throw WorkflowException.invalidState("流程当前不在运行状态，无法办理");
                    }
                    String opName = directoryService.getUserDisplayName(tenantId, userId);
                    ExecutionContext ctx = executionEngine.buildContext(inst, userId, opName, null);
                    return work.run(task, ctx);
                }));
    }

    private ActionResultVO executeOnInstance(Long tenantId, String instanceId, java.util.function.Supplier<ActionResultVO> supplier) {
        return lockManager.executeWithLock(tenantId, instanceId, 10, 30,
                () -> transactionTemplate.execute(status -> supplier.get()));
    }

    private void assertAssigneeOrProxy(WfTask task, Long userId, ExecutionContext ctx) {
        boolean isAssignee = Objects.equals(task.getAssigneeId(), userId);
        boolean isProxy = Objects.equals(task.getProxyUserId(), userId);
        if (!isAssignee && !isProxy) {
            throw WorkflowException.permissionDenied("您不是当前任务的办理人或授权代理人");
        }
        if (isProxy && !isAssignee) {
            governancePolicy.assertAgentAllowed(ctx.getGovernance());
        }
        governancePolicy.assertNotExcluded(ctx.getGovernance(), userId, "任务审批");
    }

    private Map<String, Object> mergeWritableFormData(ExecutionContext ctx, String nodeKey, Map<String, Object> submitted) {
        if (submitted == null || submitted.isEmpty()) {
            return Map.of();
        }
        WfInstance inst = ctx.getInstance();
        FormSchemaDsl schema = new FormSchemaDsl();
        if (inst.getFormId() != null) {
            WfFormVersion fv = inst.getFormVersionNo() != null
                    ? formVersionMapper.selectByFormAndVersion(inst.getTenantId(), inst.getFormId(), inst.getFormVersionNo())
                    : formVersionMapper.selectLatestByFormId(inst.getTenantId(), inst.getFormId());
            if (fv != null) {
                schema = formSchemaValidator.parse(fv.getSchemaJson());
            }
        }
        Map<String, FieldPermissionVO> perms = permissionProjector.resolvePermissions(
                inst.getTenantId(), inst.getDefinitionVersionId(), nodeKey, schema, false);
        Map<String, Object> delta = permissionProjector.filterWritableDelta(submitted, perms);
        ctx.getFormData().putAll(delta);
        if (!delta.isEmpty()) {
            formSchemaValidator.validateSubmission(schema, ctx.getFormData(), perms, false);
        }
        return delta;
    }

    private String resolveDirectReturnNode(ExecutionContext ctx, Map<String, Object> beforeForm) {
        Object anchor = ctx.getEngineState().remove("directReturnNodeKey");
        if (anchor == null || String.valueOf(anchor).isBlank()) {
            return null;
        }
        String targetKey = String.valueOf(anchor);
        NodeDef targetNode = ctx.getGraph().node(targetKey);
        boolean recalc = true;
        if (targetNode != null && targetNode.getConfig() != null && targetNode.getConfig().getActions() != null) {
            NodeActionsConfig actCfg = targetNode.getConfig().getActions();
            recalc = !Boolean.FALSE.equals(actCfg.getRecalculateOnRoutingFieldChange());
        }
        if (recalc && rewindPlanner.hasRoutingFieldChanged(ctx.getGraph(), beforeForm, ctx.getFormData())) {
            return null;
        }
        return targetKey;
    }

    private void completeSingleTask(WfTask task, TaskStatus finalStatus) {
        LocalDateTime now = LocalDateTime.now();
        task.setStatus(finalStatus.name());
        task.setCompleteTime(now);
        if (task.getCreateTime() != null) {
            long totalMs = Math.max(0L, Duration.between(task.getCreateTime(), now).toMillis());
            task.setWaitMs(task.getReadAt() != null
                    ? Math.max(0L, Duration.between(task.getCreateTime(), task.getReadAt()).toMillis()) : totalMs);
            task.setHandleMs(task.getReadAt() != null
                    ? Math.max(0L, Duration.between(task.getReadAt(), now).toMillis()) : totalMs);
        }
        taskMapper.updateById(task);
    }

    private void recordTaskAction(WfInstance inst, WfTask task, ActionType type, Long operatorId,
                                  TaskActionReq req, String verifiedMode, Map<String, Object> formDelta) {
        WfTaskActionLog log = new WfTaskActionLog();
        log.setActionId("act_" + UUID.randomUUID().toString().replace("-", ""));
        log.setTenantId(inst.getTenantId());
        log.setInstanceId(inst.getInstanceId());
        log.setTaskId(task.getTaskId());
        log.setNodeKey(task.getNodeKey());
        log.setNodeName(task.getNodeName());
        log.setActionType(type.name());
        log.setOperatorId(operatorId);
        log.setOperatorName(directoryService.getUserDisplayName(inst.getTenantId(), operatorId));
        if (!Objects.equals(task.getAssigneeId(), operatorId) && Objects.equals(task.getProxyUserId(), operatorId)) {
            log.setOnBehalfOfUserId(task.getAssigneeId());
            log.setOnBehalfOfUserName(task.getAssigneeName());
        }
        log.setComment(req != null ? req.getComment() : null);
        log.setSignatureFileId(req != null ? req.getSignatureFileId() : null);
        log.setVerifiedMode(verifiedMode != null ? verifiedMode : "NONE");
        log.setDurationMs(task.getHandleMs());
        log.setSourceChannel(req != null && req.getSourceChannel() != null ? req.getSourceChannel() : "WEB");
        log.setCreateTime(LocalDateTime.now());
        try {
            if (req != null && req.getTargetUserIds() != null && !req.getTargetUserIds().isEmpty()) {
                log.setTargetUserIdsJson(objectMapper.writeValueAsString(req.getTargetUserIds()));
            } else if (req != null && req.getTargetUserId() != null) {
                log.setTargetUserIdsJson(objectMapper.writeValueAsString(List.of(req.getTargetUserId())));
            }
            if (formDelta != null && !formDelta.isEmpty()) {
                log.setFormDeltaJson(objectMapper.writeValueAsString(formDelta));
            }
        } catch (Exception ignored) {
        }
        WfTaskActionLog lastUrge = actionLogMapper.selectLatestByTaskAndType(inst.getTenantId(), task.getTaskId(), ActionType.URGE.name());
        if (lastUrge != null) {
            log.setLastUrgeActionId(lastUrge.getActionId());
        }
        actionLogMapper.insert(log);
    }

    private void recordInstanceAction(WfInstance inst, ActionType type, Long operatorId,
                                      String operatorName, String comment, List<Long> targetIds) {
        WfTaskActionLog log = new WfTaskActionLog();
        log.setActionId("act_" + UUID.randomUUID().toString().replace("-", ""));
        log.setTenantId(inst.getTenantId());
        log.setInstanceId(inst.getInstanceId());
        log.setActionType(type.name());
        log.setOperatorId(operatorId);
        log.setOperatorName(operatorName);
        log.setComment(comment);
        log.setVerifiedMode("NONE");
        log.setSourceChannel("WEB");
        log.setCreateTime(LocalDateTime.now());
        if (targetIds != null && !targetIds.isEmpty()) {
            try {
                log.setTargetUserIdsJson(objectMapper.writeValueAsString(targetIds));
            } catch (Exception ignored) {
            }
        }
        actionLogMapper.insert(log);
    }

    private WfInstance requireInstance(Long tenantId, String instanceId) {
        WfInstance inst = instanceMapper.selectByTenantAndId(tenantId, instanceId);
        if (inst == null) {
            throw WorkflowException.notFound("流程实例不存在: " + instanceId);
        }
        return inst;
    }

    private ActionResultVO resultOf(WfInstance inst, String taskId, String msg) {
        ActionResultVO vo = new ActionResultVO();
        vo.setInstanceId(inst.getInstanceId());
        vo.setTaskId(taskId);
        vo.setInstanceStatus(inst.getStatus());
        vo.setMessage(msg);
        return vo;
    }

    @FunctionalInterface
    private interface TaskWork {
        ActionResultVO run(WfTask task, ExecutionContext ctx);
    }
}
