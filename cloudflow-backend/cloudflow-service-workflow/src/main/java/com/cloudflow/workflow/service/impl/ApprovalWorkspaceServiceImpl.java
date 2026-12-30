package com.cloudflow.workflow.service.impl;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.audit.annotation.Audit;
import com.cloudflow.common.core.context.UserContext;
import com.cloudflow.common.core.domain.R;
import com.cloudflow.workflow.domain.WfCountersignTask;
import com.cloudflow.workflow.domain.WfNodeConfig;
import com.cloudflow.workflow.domain.WfProcessDefinition;
import com.cloudflow.workflow.domain.dto.approval.ApprovalTaskActionDTO;
import com.cloudflow.workflow.domain.dto.approval.WfApprovalListQueryDTO;
import com.cloudflow.workflow.domain.vo.CountersignProgressVO;
import com.cloudflow.workflow.domain.vo.FieldPermissionVO;
import com.cloudflow.workflow.domain.vo.FlowchartVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalWorkspaceViewVO;
import com.cloudflow.workflow.domain.vo.approval.WfApprovalCenterPageVO;
import com.cloudflow.workflow.domain.vo.approval.WfApprovalListItemVO;
import com.cloudflow.workflow.domain.vo.approval.WfApprovalTabCountsVO;
import com.cloudflow.workflow.domain.vo.approval.WfWorkplacePendingVO;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.ApprovalCenterMapper;
import com.cloudflow.workflow.model.WorkflowGraphModelResolver;
import com.cloudflow.workflow.model.WorkflowRuntimeGraph;
import com.cloudflow.workflow.service.ApprovalWorkspaceService;
import com.cloudflow.workflow.service.FormDataPermissionFilter;
import com.cloudflow.workflow.service.ICountersignService;
import com.cloudflow.workflow.service.IProcessCopyService;
import com.cloudflow.workflow.service.IWfInstanceService;
import com.cloudflow.workflow.service.IWfTaskService;
import com.cloudflow.workflow.service.WorkflowFormAccessService;
import com.cloudflow.workflow.service.WorkflowPermissionService;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

/**
 * 流程审批中心与沉浸式审批抽屉单接口聚合服务实现（100% XML 只读查询，零 JSON 拦截篡改）。
 */
@Service
@RequiredArgsConstructor
public class ApprovalWorkspaceServiceImpl implements ApprovalWorkspaceService {

    private static final List<String> DEFAULT_REJECT_STRATEGIES = List.of(
            "TO_INITIATOR", "TO_PREVIOUS_NODE", "TO_SPECIFIED_NODE", "TERMINATE"
    );

    private final ApprovalCenterMapper approvalCenterMapper;
    private final WorkflowFormAccessService formAccessService;
    private final WorkflowPermissionService permissionService;
    private final WorkflowGraphModelResolver graphModelResolver;
    private final IWfTaskService wfTaskService;
    private final IWfInstanceService wfInstanceService;
    private final ICountersignService countersignService;
    private final IProcessCopyService processCopyService;

    @Override
    public WfApprovalCenterPageVO queryApprovalCenter(WfApprovalListQueryDTO query) {
        Long tenantId = requireTenantId();
        Long userId = requireUserId();
        WfApprovalListQueryDTO safeQuery = query != null ? query : new WfApprovalListQueryDTO();
        int pageNum = safeQuery.getPageNum() == null || safeQuery.getPageNum() < 1 ? 1 : safeQuery.getPageNum();
        int pageSize = safeQuery.getPageSize() == null || safeQuery.getPageSize() < 1
                ? 20 : Math.min(safeQuery.getPageSize(), 100);
        String tab = StringUtils.hasText(safeQuery.getTab())
                ? safeQuery.getTab().trim().toUpperCase(Locale.ROOT) : "TODO";

        Page<WfApprovalListItemVO> pageRequest = new Page<>(pageNum, pageSize);
        Page<WfApprovalListItemVO> pageResult;
        switch (tab) {
            case "DONE" -> pageResult = approvalCenterMapper.selectDonePage(pageRequest, tenantId, userId, safeQuery);
            case "INITIATED" -> pageResult = approvalCenterMapper.selectInitiatedPage(pageRequest, tenantId, userId, safeQuery);
            case "CC" -> pageResult = approvalCenterMapper.selectCcPage(pageRequest, tenantId, userId, safeQuery);
            case "DRAFTS" -> pageResult = approvalCenterMapper.selectDraftsPage(pageRequest, tenantId, userId, safeQuery);
            default -> pageResult = approvalCenterMapper.selectTodoPage(pageRequest, tenantId, userId, safeQuery);
        }

        WfApprovalTabCountsVO counts = approvalCenterMapper.selectTabCounts(tenantId, userId);
        if (counts == null) {
            counts = new WfApprovalTabCountsVO();
        }

        WfApprovalCenterPageVO result = new WfApprovalCenterPageVO();
        result.setItems(pageResult.getRecords() != null ? pageResult.getRecords() : Collections.emptyList());
        result.setTotal(pageResult.getTotal());
        result.setPageNum(pageNum);
        result.setPageSize(pageSize);
        result.setCounts(counts);
        return result;
    }

    @Override
    public ApprovalWorkspaceViewVO getApprovalWorkspace(String instanceId, String taskId) {
        Long tenantId = requireTenantId();
        Long userId = requireUserId();

        WorkflowFormAccessService.ReadContext readContext = formAccessService.instance(instanceId, taskId);
        ApprovalWorkspaceViewVO.InstanceSummary instanceSummary =
                approvalCenterMapper.selectInstanceSummary(tenantId, instanceId);
        if (instanceSummary == null) {
            throw WorkflowException.instanceNotFound(instanceId);
        }
        if (instanceSummary.getStartTime() != null) {
            LocalDateTime endBoundary = instanceSummary.getEndTime() != null
                    ? instanceSummary.getEndTime() : LocalDateTime.now();
            long elapsed = Math.max(0L, Duration.between(instanceSummary.getStartTime(), endBoundary).getSeconds());
            instanceSummary.setElapsedSeconds(elapsed);
        }

        ApprovalWorkspaceViewVO.CurrentTask currentTask = StringUtils.hasText(taskId)
                ? approvalCenterMapper.selectTaskDetailById(tenantId, taskId)
                : approvalCenterMapper.selectActiveTaskForUser(tenantId, instanceId, userId);

        List<ApprovalWorkspaceViewVO.TraceItem> histories = approvalCenterMapper.selectTaskHistories(tenantId, instanceId);
        if (histories == null) {
            histories = Collections.emptyList();
        }
        List<ApprovalWorkspaceViewVO.ActiveNode> activeNodes = approvalCenterMapper.selectActiveNodes(tenantId, instanceId);
        if (activeNodes == null) {
            activeNodes = Collections.emptyList();
        }
        List<ApprovalWorkspaceViewVO.AttachmentItem> attachments = approvalCenterMapper.selectAttachments(tenantId, instanceId);
        if (attachments == null) {
            attachments = Collections.emptyList();
        }

        if (currentTask != null) {
            currentTask.setAllowedActions(buildAllowedActions(instanceSummary, currentTask, userId));
            currentTask.setRejectableNodes(buildRejectableNodes(readContext.definition(), histories, currentTask.getNodeKey()));
            currentTask.setRejectStrategies(DEFAULT_REJECT_STRATEGIES);
            currentTask.setCountersignProgress(resolveCountersignProgress(instanceId, currentTask.getNodeKey()));
        }

        ApprovalWorkspaceViewVO.FormView formView = buildFormView(readContext, attachments);
        ApprovalWorkspaceViewVO.BusinessCard businessCard = buildBusinessCard(instanceSummary, formView.getFormData());

        ApprovalWorkspaceViewVO.TraceView traceView = new ApprovalWorkspaceViewVO.TraceView();
        traceView.setHistories(histories);
        traceView.setActiveNodes(activeNodes);
        traceView.setFlowchart(loadMaskedFlowchart(instanceId));

        ApprovalWorkspaceViewVO workspace = new ApprovalWorkspaceViewVO();
        workspace.setInstance(instanceSummary);
        workspace.setCurrentTask(currentTask);
        workspace.setFormView(formView);
        workspace.setBusinessCard(businessCard);
        workspace.setTraceView(traceView);
        return workspace;
    }

    @Override
    public WfWorkplacePendingVO getWorkplacePendingSummary(Long userId, int limit) {
        Long tenantId = requireTenantId();
        Long effectiveUserId = userId != null ? userId : requireUserId();
        int safeLimit = limit <= 0 ? 5 : Math.min(limit, 20);
        WfApprovalTabCountsVO counts = approvalCenterMapper.selectTabCounts(tenantId, effectiveUserId);
        List<WfWorkplacePendingVO.PendingTaskBrief> items =
                approvalCenterMapper.selectPendingBriefs(tenantId, effectiveUserId, safeLimit);

        WfWorkplacePendingVO vo = new WfWorkplacePendingVO();
        vo.setPendingCount(counts != null ? (int) counts.getTodoCount() : 0);
        vo.setOverdueCount(counts != null ? (int) counts.getOverdueTodoCount() : 0);
        vo.setItems(items != null ? items : Collections.emptyList());
        return vo;
    }

    @Override
    public void approveTask(String taskId, ApprovalTaskActionDTO dto) {
        ApprovalTaskActionDTO safe = dto != null ? dto : new ApprovalTaskActionDTO();
        R<?> result = wfTaskService.completeTask(taskId, "APPROVE", safe.getComment(), safe.getFormData(), null);
        assertResultSuccess(result, "审批通过操作失败");
    }

    @Override
    public void rejectTask(String taskId, ApprovalTaskActionDTO dto) {
        ApprovalTaskActionDTO safe = dto != null ? dto : new ApprovalTaskActionDTO();
        String comment = StringUtils.hasText(safe.getComment()) ? safe.getComment().trim() : "驳回审批";
        R<?> result;
        if (StringUtils.hasText(safe.getTargetNodeKey()) || StringUtils.hasText(safe.getRejectStrategy())) {
            result = wfTaskService.rejectTask(taskId,
                    StringUtils.hasText(safe.getTargetNodeKey()) ? safe.getTargetNodeKey().trim() : null,
                    comment,
                    safe.getRejectStrategy());
        } else {
            result = wfTaskService.completeTask(taskId, "REJECT", comment, safe.getFormData(), null);
        }
        assertResultSuccess(result, "驳回操作失败");
    }

    @Override
    public void transferTask(String taskId, ApprovalTaskActionDTO dto) {
        if (dto == null || dto.getTargetUserId() == null) {
            throw WorkflowException.validationError("请选择转办目标审批人");
        }
        R<?> result = wfTaskService.completeTask(taskId, "DELEGATE", dto.getComment(), null,
                String.valueOf(dto.getTargetUserId()));
        assertResultSuccess(result, "转办操作失败");
    }

    @Override
    public void consultTask(String taskId, ApprovalTaskActionDTO dto) {
        if (dto == null || dto.getTargetUserId() == null) {
            throw WorkflowException.validationError("请选择委派征询对象");
        }
        R<?> result = wfTaskService.consultTask(taskId, dto.getTargetUserId(), dto.getComment());
        assertResultSuccess(result, "委派征询操作失败");
    }

    @Override
    public void urgeTask(String taskId, ApprovalTaskActionDTO dto) {
        String reason = dto != null ? dto.getComment() : null;
        R<?> result = wfTaskService.urgeTask(taskId, reason);
        assertResultSuccess(result, "催办操作失败");
    }

    @Override
    public void addSign(String taskId, ApprovalTaskActionDTO dto) {
        if (dto == null || dto.getSignUserIds() == null || dto.getSignUserIds().isEmpty()) {
            throw WorkflowException.validationError("请选择需要加签的人员");
        }
        R<?> result = wfTaskService.addSignature(taskId, dto.getSignUserIds(), dto.getComment());
        assertResultSuccess(result, "加签操作失败");
    }

    @Override
    @Audit(name = "审批减签", highRisk = true)
    public void removeSign(String taskId, ApprovalTaskActionDTO dto) {
        if (dto == null || dto.getSignUserIds() == null || dto.getSignUserIds().isEmpty()) {
            throw WorkflowException.validationError("请选择需要减签的人员");
        }
        R<?> result = wfTaskService.reductionSignature(taskId, dto.getSignUserIds(), dto.getComment());
        assertResultSuccess(result, "减签操作失败");
    }

    @Override
    public void withdrawInstance(String instanceId) {
        R<?> result = wfInstanceService.recallProcess(instanceId);
        assertResultSuccess(result, "撤回流程失败");
    }

    @Override
    @Audit(name = "审批工作台终止流程", highRisk = true)
    public void terminateInstance(String instanceId, ApprovalTaskActionDTO dto) {
        String reason = dto != null && StringUtils.hasText(dto.getComment())
                ? dto.getComment().trim() : "管理员从审批台终止";
        R<?> result = wfInstanceService.terminateProcess(instanceId, reason);
        assertResultSuccess(result, "终止流程失败");
    }

    @Override
    public void markCopyRead(Long copyId) {
        processCopyService.markAsRead(copyId, requireUserId());
    }

    private CountersignProgressVO resolveCountersignProgress(String instanceId, String nodeKey) {
        if (!StringUtils.hasText(nodeKey)) {
            return null;
        }
        try {
            WfCountersignTask csTask = countersignService.getCountersignByNode(instanceId, nodeKey);
            if (csTask == null || !StringUtils.hasText(csTask.getCountersignId())) {
                return null;
            }
            return countersignService.getCountersignProgress(csTask.getCountersignId());
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private FlowchartVO loadMaskedFlowchart(String instanceId) {
        try {
            return wfInstanceService.getFlowchartData(instanceId);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private ApprovalWorkspaceViewVO.AllowedActions buildAllowedActions(
            ApprovalWorkspaceViewVO.InstanceSummary instance,
            ApprovalWorkspaceViewVO.CurrentTask task,
            Long userId) {
        ApprovalWorkspaceViewVO.AllowedActions actions = new ApprovalWorkspaceViewVO.AllowedActions();
        boolean running = "RUNNING".equalsIgnoreCase(instance.getStatus())
                || "APPROVING".equalsIgnoreCase(instance.getStatus());
        boolean taskTodo = "TODO".equalsIgnoreCase(task.getStatus());
        boolean isAdmin = permissionService.isAdmin(userId);
        boolean isAssignee = Objects.equals(task.getAssigneeId(), userId)
                || Objects.equals(task.getProxyUserId(), userId)
                || isAdmin;
        boolean canHandle = running && taskTodo && isAssignee;
        boolean isCountersign = "COUNTERSIGN".equalsIgnoreCase(task.getTaskKind())
                || "COUNTERSIGN".equalsIgnoreCase(task.getTaskType())
                || "PARALLEL".equalsIgnoreCase(task.getTaskType());
        boolean isConsult = "CONSULT".equalsIgnoreCase(task.getTaskKind());
        boolean isStarter = Objects.equals(instance.getStartUserId(), userId);

        actions.setCanApprove(canHandle);
        actions.setCanReject(canHandle && !isConsult);
        actions.setCanTransfer(canHandle && !isConsult);
        actions.setCanConsult(canHandle && !isConsult);
        actions.setCanAddSign(canHandle && isCountersign);
        actions.setCanRemoveSign(canHandle && isCountersign);
        actions.setCanWithdraw(running && isStarter);
        actions.setCanUrge(running && (isStarter || isAdmin));
        actions.setCanTerminate(running && isAdmin);
        return actions;
    }

    private List<ApprovalWorkspaceViewVO.RejectableNode> buildRejectableNodes(
            WfProcessDefinition definition,
            List<ApprovalWorkspaceViewVO.TraceItem> histories,
            String currentNodeKey) {
        Map<String, String> nodes = new LinkedHashMap<>();
        for (ApprovalWorkspaceViewVO.TraceItem history : histories) {
            if (!StringUtils.hasText(history.getNodeKey()) || Objects.equals(history.getNodeKey(), currentNodeKey)) {
                continue;
            }
            String label = StringUtils.hasText(history.getNodeName()) ? history.getNodeName() : history.getNodeKey();
            nodes.putIfAbsent(history.getNodeKey(), label);
        }
        if (nodes.isEmpty() && definition != null && StringUtils.hasText(definition.getModelJson())) {
            try {
                WorkflowRuntimeGraph graph = graphModelResolver.parseRuntimeGraph(definition.getModelJson());
                if (graph != null && graph.getNodeIds() != null) {
                    for (String nodeId : graph.getNodeIds()) {
                        WfNodeConfig node = graph.getNode(nodeId);
                        if (node != null && StringUtils.hasText(node.getId())
                                && !Objects.equals(node.getId(), currentNodeKey)
                                && !"END".equalsIgnoreCase(node.getType())) {
                            nodes.putIfAbsent(node.getId(),
                                    StringUtils.hasText(node.getTitle()) ? node.getTitle() : node.getId());
                        }
                    }
                }
            } catch (RuntimeException ignored) {
                // 模型解析异常不影响主抽屉展示
            }
        }
        List<ApprovalWorkspaceViewVO.RejectableNode> list = new ArrayList<>(nodes.size());
        for (Map.Entry<String, String> entry : nodes.entrySet()) {
            ApprovalWorkspaceViewVO.RejectableNode item = new ApprovalWorkspaceViewVO.RejectableNode();
            item.setNodeKey(entry.getKey());
            item.setNodeName(entry.getValue());
            list.add(item);
        }
        return list;
    }

    private ApprovalWorkspaceViewVO.FormView buildFormView(
            WorkflowFormAccessService.ReadContext readContext,
            List<ApprovalWorkspaceViewVO.AttachmentItem> attachments) {
        ApprovalWorkspaceViewVO.FormView formView = new ApprovalWorkspaceViewVO.FormView();
        formView.setNodeKey(readContext.nodeKey());
        formView.setAttachments(attachments);

        if (readContext.form() != null) {
            FormDataPermissionFilter.Projection projection =
                    formAccessService.projection(readContext, readContext.rawValues());
            formView.setFormId(readContext.form().getFormId());
            formView.setFormName(readContext.form().getFormName());
            formView.setFormVersion(readContext.form().getVersion());
            formView.setFields(projection.fields());
            formView.setFormData(projection.values());
            formView.setFieldPermissions(projection.permissions());

            Set<String> editable = new LinkedHashSet<>();
            Set<String> required = new LinkedHashSet<>();
            if (projection.permissions() != null) {
                for (FieldPermissionVO perm : projection.permissions()) {
                    if (Boolean.TRUE.equals(perm.editableFlag())) {
                        editable.add(perm.fieldId());
                    }
                    if (Boolean.TRUE.equals(perm.requiredFlag())) {
                        required.add(perm.fieldId());
                    }
                }
            }
            formView.setEditableFields(new ArrayList<>(editable));
            formView.setRequiredFields(new ArrayList<>(required));
        } else {
            Map<String, Object> visible = formAccessService.getVisibleVariables(readContext, readContext.rawValues());
            formView.setFormData(visible);
            formView.setFieldPermissions(Collections.emptyList());
            formView.setEditableFields(Collections.emptyList());
            formView.setRequiredFields(Collections.emptyList());
        }
        return formView;
    }

    private ApprovalWorkspaceViewVO.BusinessCard buildBusinessCard(
            ApprovalWorkspaceViewVO.InstanceSummary instance,
            Map<String, Object> visibleData) {
        if (!StringUtils.hasText(instance.getBusinessKey()) && (visibleData == null || visibleData.isEmpty())) {
            return null;
        }
        ApprovalWorkspaceViewVO.BusinessCard card = new ApprovalWorkspaceViewVO.BusinessCard();
        String key = instance.getBusinessKey() != null ? instance.getBusinessKey() : "";
        String prefix = key.contains(":") ? key.substring(0, key.indexOf(':')) : instance.getProcessDefKey();
        card.setBusinessType(prefix);
        card.setBusinessKey(key);
        card.setSummaryTitle(StringUtils.hasText(instance.getProcessName()) ? instance.getProcessName() : "关联业务单据");
        card.setRoutePath(resolveRoutePath(prefix, key));

        List<ApprovalWorkspaceViewVO.BusinessCardField> fields = new ArrayList<>();
        addCardField(fields, "流程编号", instance.getProcessNo());
        if (StringUtils.hasText(key)) {
            addCardField(fields, "业务单号", key);
        }
        if (visibleData != null) {
            int added = 0;
            for (Map.Entry<String, Object> entry : visibleData.entrySet()) {
                if (added >= 6) {
                    break;
                }
                if (entry.getKey() == null || entry.getKey().startsWith("_") || entry.getValue() == null) {
                    continue;
                }
                if (entry.getValue() instanceof Map || entry.getValue() instanceof Collection) {
                    continue;
                }
                String text = String.valueOf(entry.getValue()).trim();
                if (!text.isEmpty()) {
                    addCardField(fields, entry.getKey(), text);
                    added++;
                }
            }
        }
        card.setFields(fields);
        return card;
    }

    private void addCardField(List<ApprovalWorkspaceViewVO.BusinessCardField> fields, String label, String value) {
        if (!StringUtils.hasText(value)) {
            return;
        }
        ApprovalWorkspaceViewVO.BusinessCardField field = new ApprovalWorkspaceViewVO.BusinessCardField();
        field.setLabel(label);
        field.setValue(value);
        fields.add(field);
    }

    String resolveRoutePath(String prefix, String businessKey) {
        if (!StringUtils.hasText(prefix)) {
            return null;
        }
        String lower = prefix.toLowerCase(Locale.ROOT);
        String basePath = null;
        if (lower.contains("quote")) {
            basePath = "/office/crm/quotes";
        } else if (lower.contains("opportunity") || lower.contains("opp")) {
            basePath = "/crm/opportunities";
        } else if (lower.contains("refund") || lower.contains("receivable") || lower.contains("commission")) {
            basePath = "/crm/receivables";
        } else if (lower.contains("lead")) {
            basePath = "/crm/leads";
        } else if (lower.contains("crm") || lower.contains("customer") || lower.contains("credit")) {
            basePath = "/crm/customers";
        } else if (lower.contains("contract")) {
            basePath = "/office/contracts";
        } else if (lower.contains("trip")) {
            basePath = "/office/business-trip";
        } else if (lower.contains("expense")) {
            basePath = "/expense/claim";
        } else if (lower.contains("payment")) {
            basePath = "/payment/request";
        } else if (lower.contains("budget")) {
            basePath = "/office/budget";
        } else if (lower.contains("rfq")) {
            basePath = "/office/rfqs";
        } else if (lower.contains("purchase")) {
            basePath = "/office/purchase-request";
        } else if (lower.contains("timesheet")) {
            basePath = "/office/project/timesheets";
        } else if (lower.contains("project")) {
            basePath = "/office/project";
        } else if (lower.contains("meeting")) {
            basePath = "/meeting-room";
        } else if (lower.contains("seal") || lower.contains("license")) {
            basePath = "/admin/seal";
        } else if (lower.contains("vehicle")) {
            basePath = "/admin/vehicle/list";
        } else if (lower.contains("asset")) {
            basePath = "/admin/asset";
        } else if (lower.contains("consumable")) {
            basePath = "/admin/consumable";
        } else if (lower.contains("settlement") || lower.contains("severance")) {
            basePath = "/hr/final-settlements";
        } else if (lower.contains("lifecycle") || lower.contains("onboard") || lower.contains("resign")
                || lower.contains("transfer") || lower.contains("regular")) {
            basePath = "/hr/lifecycle";
        } else if (lower.contains("leave") || lower.contains("attendance") || lower.contains("overtime")
                || lower.contains("shift") || lower.contains("appeal")) {
            basePath = "/hr/attendance";
        } else if (lower.contains("advance")) {
            basePath = "/hr/advances";
        } else if (lower.contains("benefit")) {
            basePath = "/hr/benefits";
        } else if (lower.contains("payroll") || lower.contains("salary") || lower.contains("comp")) {
            basePath = "/hr/payroll";
        } else if (lower.contains("recruit") || lower.contains("offer") || lower.contains("requisition")) {
            basePath = "/hr/recruitment";
        } else if (lower.contains("performance") || lower.contains("appraisal")) {
            basePath = "/hr/performance";
        } else if (lower.contains("training")) {
            basePath = "/hr/training";
        } else if (lower.contains("grievance") || lower.contains("dispute") || lower.contains("injury")) {
            basePath = "/hr/relations";
        } else if (lower.contains("hr")) {
            basePath = "/hr/employees";
        }
        if (basePath == null) {
            return null;
        }
        if (StringUtils.hasText(businessKey) && businessKey.contains(":")) {
            String rawId = businessKey.substring(businessKey.indexOf(':') + 1).trim();
            if (rawId.matches("[A-Za-z0-9_-]{1,64}")) {
                return basePath + "?bizId=" + rawId;
            }
        }
        return basePath;
    }

    private void assertResultSuccess(R<?> result, String fallbackMsg) {
        if (result == null || !result.isSuccess()) {
            String message = result != null && StringUtils.hasText(result.getMsg()) ? result.getMsg() : fallbackMsg;
            throw WorkflowException.invalidState(message);
        }
    }

    private Long requireTenantId() {
        Long tenantId = UserContext.getTenantId();
        if (tenantId == null) {
            throw WorkflowException.permissionDenied("缺少租户上下文");
        }
        return tenantId;
    }

    private Long requireUserId() {
        Long userId = UserContext.getUserId();
        if (userId == null) {
            throw WorkflowException.permissionDenied("用户未登录");
        }
        return userId;
    }
}
