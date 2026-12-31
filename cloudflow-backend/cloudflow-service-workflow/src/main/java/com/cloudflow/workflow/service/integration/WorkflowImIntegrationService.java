package com.cloudflow.workflow.service.integration;

import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.common.core.exception.ServiceException;
import com.cloudflow.common.security.im.ImTaskCallbacks;
import com.cloudflow.common.security.im.ImTaskTodos;
import com.cloudflow.common.tenant.TenantBroker;
import com.cloudflow.common.tenant.TenantContext;
import com.cloudflow.workflow.client.ImCallbackVerificationClient;
import com.cloudflow.workflow.client.ImTodoVerificationClient;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.TaskActionReq;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.ApprovalWorkspaceVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.SummaryFieldVO;
import com.cloudflow.workflow.domain.vo.common.RemoteReferenceModels;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfTaskActionLogMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.mapper.WorkflowIntegrationMapper;
import com.cloudflow.workflow.service.approval.AgentRuleService;
import com.cloudflow.workflow.service.approval.ApprovalQueryService;
import com.cloudflow.workflow.service.approval.TaskActionService;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 企业微信/钉钉/飞书 IM 审批集成统一服务（100% 兼容现有双向验权、卡片投影、状态核对、扫描与交互审批回调）。
 */
@Service
@RequiredArgsConstructor
public class WorkflowImIntegrationService {

    private final WorkflowIntegrationMapper integrationMapper;
    private final WfTaskMapper taskMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfTaskActionLogMapper actionLogMapper;
    private final ImTodoVerificationClient todoVerifier;
    private final ImCallbackVerificationClient callbackVerifier;
    private final ApprovalQueryService approvalQueryService;
    private final TaskActionService taskActionService;
    private final AgentRuleService agentRuleService;

    public ImTaskTodos.Page scan(ImTaskTodos.Scan request) {
        UserContext.clear();
        TenantContext.clear();
        try {
            if (request == null) {
                throw new IllegalArgumentException("待办扫描请求缺失");
            }
            List<WfTask> tasks = TenantBroker.applyWithoutTenant(
                    ignored -> integrationMapper.selectPendingImScanTasks(request.afterTaskId()));
            List<ImTaskTodos.Candidate> candidates = new ArrayList<>();
            for (WfTask task : tasks) {
                if (task.getTenantId() == null || task.getAssigneeId() == null || task.getLockVersion() == null) {
                    continue;
                }
                List<Long> receivers = new ArrayList<>();
                receivers.add(task.getAssigneeId());
                if (task.getProxyUserId() != null && !Objects.equals(task.getProxyUserId(), task.getAssigneeId())
                        && agentRuleService.canRead(task, task.getProxyUserId())) {
                    receivers.add(task.getProxyUserId());
                }
                candidates.add(new ImTaskTodos.Candidate(
                        task.getTenantId(), task.getTaskId(), task.getLockVersion(), receivers));
            }
            String nextCursor = tasks.size() == 100 ? tasks.get(tasks.size() - 1).getTaskId() : null;
            return new ImTaskTodos.Page(nextCursor, candidates);
        } finally {
            UserContext.clear();
            TenantContext.clear();
        }
    }

    public ImTaskTodos.Projection project(ImTaskTodos.Request request) {
        UserContext.clear();
        TenantContext.clear();
        try {
            if (request == null) {
                throw stale();
            }
            UserContext.setTenantId(request.tenantId());
            TenantContext.setTenantId(request.tenantId());
            ImTaskTodos.Actor actor = verifyTodoActor(request);
            setupImUserContext(actor.userId(), actor.permissions());

            WfTask task = taskMapper.selectByTenantAndId(request.tenantId(), actor.taskId());
            if (task == null) {
                return ImTaskTodos.Projection.terminal(request, historicalState(request.tenantId(), actor.taskId()));
            }
            if (!"TODO".equals(task.getStatus())) {
                return ImTaskTodos.Projection.terminal(request,
                        Set.of("COMPLETED", "REJECTED").contains(task.getStatus()) ? "COMPLETED" : "CANCELLED");
            }
            if (!Objects.equals(task.getLockVersion(), actor.assignmentVersion())) {
                return ImTaskTodos.Projection.terminal(request, "CANCELLED");
            }
            WfInstance inst = instanceMapper.selectByTenantAndId(request.tenantId(), task.getInstanceId());
            if (inst == null || !"RUNNING".equals(inst.getStatus())) {
                return ImTaskTodos.Projection.terminal(request, "CANCELLED");
            }

            ApprovalWorkspaceVO ws = approvalQueryService.getWorkspace(request.tenantId(), actor.userId(), inst.getInstanceId(), task.getTaskId());
            boolean direct = ws.getVerification() == null
                    || (!ws.getVerification().isRequireSignature() && "NONE".equals(ws.getVerification().getSecondaryAuth()));
            List<ImTaskTodos.Field> fields = new ArrayList<>();
            if (ws.getBusinessCard() != null && ws.getBusinessCard().getFields() != null) {
                for (SummaryFieldVO f : ws.getBusinessCard().getFields()) {
                    fields.add(new ImTaskTodos.Field(f.getLabel(), f.getValue()));
                    if (fields.size() >= 6) {
                        break;
                    }
                }
            }
            return new ImTaskTodos.Projection(request, "ACTIVE", inst.getInstanceId(),
                    safeTitle(inst.getTitle(), inst.getProcessName()),
                    safeTitle(inst.getStartUserName(), "流程发起人"),
                    direct, fields);
        } finally {
            UserContext.clear();
            TenantContext.clear();
        }
    }

    public ImTaskTodos.Status status(ImTaskTodos.Request request) {
        UserContext.clear();
        TenantContext.clear();
        try {
            if (request == null) {
                throw stale();
            }
            UserContext.setTenantId(request.tenantId());
            TenantContext.setTenantId(request.tenantId());
            ImTaskTodos.Actor actor = verifyTodoActor(request);
            WfTask task = taskMapper.selectByTenantAndId(request.tenantId(), actor.taskId());
            String state;
            if (task == null) {
                state = historicalState(request.tenantId(), actor.taskId());
            } else if (!"TODO".equals(task.getStatus())) {
                state = Set.of("COMPLETED", "REJECTED").contains(task.getStatus()) ? "COMPLETED" : "CANCELLED";
            } else if (!Objects.equals(task.getLockVersion(), actor.assignmentVersion())) {
                state = "CANCELLED";
            } else {
                WfInstance inst = instanceMapper.selectByTenantAndId(request.tenantId(), task.getInstanceId());
                state = (inst != null && "RUNNING".equals(inst.getStatus())) ? "ACTIVE" : "CANCELLED";
            }
            return new ImTaskTodos.Status(request, state);
        } finally {
            UserContext.clear();
            TenantContext.clear();
        }
    }

    public ImTaskCallbacks.Outcome complete(ImTaskCallbacks.Request request) {
        UserContext.clear();
        TenantContext.clear();
        try {
            TenantContext.setTenantId(request.tenantId());
            UserContext.setTenantId(request.tenantId());
            if (findCompletedAction(request) != null) {
                return new ImTaskCallbacks.Outcome("COMPLETED", "IM_TASK_COMPLETED");
            }
            R<ImTaskCallbacks.Actor> verifyRes = callbackVerifier.verify(request);
            if (verifyRes == null || !verifyRes.isSuccess() || verifyRes.getData() == null) {
                return new ImTaskCallbacks.Outcome("RETRYABLE", "IM_VERIFICATION_UNAVAILABLE");
            }
            ImTaskCallbacks.Actor actor = verifyRes.getData();
            setupImUserContext(actor.userId(), Set.of("workflow:task:approve", "workflow:task:reject"));

            TaskActionReq actionReq = new TaskActionReq();
            actionReq.setSourceChannel("IM");
            actionReq.setComment("REJECT".equalsIgnoreCase(actor.action()) ? "企业微信快捷驳回" : "企业微信快捷同意");
            actionReq.setRejectStrategy("TERMINATE");

            if ("REJECT".equalsIgnoreCase(actor.action())) {
                taskActionService.reject(actor.tenantId(), actor.userId(), actor.taskId(), actionReq);
            } else {
                taskActionService.approve(actor.tenantId(), actor.userId(), actor.taskId(), actionReq);
            }
            return new ImTaskCallbacks.Outcome("COMPLETED", "IM_TASK_COMPLETED");
        } catch (WorkflowException ex) {
            boolean retry = Set.of("SYSTEM_BUSY", "INVALID_STATE").contains(ex.getCode());
            return new ImTaskCallbacks.Outcome(retry ? "RETRYABLE" : "REJECTED", ex.getCode());
        } catch (Exception ex) {
            return new ImTaskCallbacks.Outcome("RETRYABLE", "IM_TASK_RETRY");
        } finally {
            UserContext.clear();
            TenantContext.clear();
        }
    }

    private String findCompletedAction(ImTaskCallbacks.Request request) {
        R<RemoteReferenceModels.ImCallbackHistoryContextVO> res = callbackVerifier.historyContext(request);
        RemoteReferenceModels.ImCallbackHistoryContextVO ctx = res != null && res.isSuccess() ? res.getData() : null;
        if (ctx == null || ctx.getTaskId() == null) {
            return null;
        }
        return integrationMapper.selectImCallbackActionId(
                request.tenantId(), String.valueOf(request.callbackId()), ctx.getTaskId(), ctx.getReceiverUserId(), ctx.getActionType());
    }

    private ImTaskTodos.Actor verifyTodoActor(ImTaskTodos.Request request) {
        R<ImTaskTodos.Actor> response = todoVerifier.verify(request);
        if (response == null || !response.isSuccess() || response.getData() == null) {
            int code = response != null && (response.getCode() == 403 || response.getCode() == 409) ? response.getCode() : 503;
            throw new ServiceException("企业通信待办接收人核验失败", code);
        }
        return response.getData();
    }

    private String historicalState(Long tenantId, String taskId) {
        String act = actionLogMapper.selectLatestActionByTask(tenantId, taskId);
        return Set.of("APPROVE", "COMPLETE_HANDLING", "REJECT", "REJECT_JUMP").contains(Objects.toString(act, ""))
                ? "COMPLETED" : "CANCELLED";
    }

    private void setupImUserContext(Long userId, Set<String> perms) {
        UserContext.setUserId(userId);
        UserContext.setUserName("im:" + userId);
        UserContext.setRoles(Set.of());
        UserContext.setPermissions(perms != null ? perms : Set.of());
        UserContext.setDsType(4);
        UserContext.setDsDeptIds(List.of());
    }

    private String safeTitle(String primary, String fallback) {
        if (primary != null && !primary.isBlank()) {
            return primary.replaceAll("[\\p{Cc}\\p{Cf}]", " ").strip();
        }
        return fallback != null ? fallback : "待处理流程";
    }

    private static ServiceException stale() {
        return new ServiceException("企业通信待办状态已变更", 409);
    }
}
