package com.cloudflow.workflow.service.approval;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.cloudflow.common.core.domain.PageResult;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeDef;
import com.cloudflow.common.workflow.callback.registry.BusinessTypeRegistry;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl;
import com.cloudflow.workflow.domain.dsl.FormSchemaDsl.FormItemDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeActionsConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.dto.approval.ApprovalDtos.TaskListQuery;
import com.cloudflow.workflow.domain.entity.WfCountersignGroup;
import com.cloudflow.workflow.domain.entity.WfCountersignVote;
import com.cloudflow.workflow.domain.entity.WfDefinitionVersion;
import com.cloudflow.workflow.domain.entity.WfFormVersion;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.entity.WfTaskActionLog;
import com.cloudflow.workflow.domain.enums.ActionType;
import com.cloudflow.workflow.domain.enums.InstanceStatus;
import com.cloudflow.workflow.domain.enums.TaskKind;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.ApprovalTaskItemVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.ApprovalWorkspaceVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.AttachmentVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.BusinessCardVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.CommentItemVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.CountersignProgressVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.CountersignVoteVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.CurrentTaskVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.FieldPermissionVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.InstanceSummaryVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.SignatureVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.SummaryFieldVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.SwimlaneItemVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.TabCountsVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.TaskListResponseVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.TrailStepVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.VerificationRequirementVO;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.WaterfallItemVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.domain.vo.inner.InnerContractModels;
import com.cloudflow.workflow.engine.core.GraphCompiler;
import com.cloudflow.workflow.engine.core.GraphCompiler.CompiledGraph;
import com.cloudflow.workflow.engine.rewind.RewindPlanner;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.ApprovalQueryMapper;
import com.cloudflow.workflow.mapper.WfCopyRecordMapper;
import com.cloudflow.workflow.mapper.WfCountersignGroupMapper;
import com.cloudflow.workflow.mapper.WfCountersignVoteMapper;
import com.cloudflow.workflow.mapper.WfDefinitionVersionMapper;
import com.cloudflow.workflow.mapper.WfFormVersionMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfNodeExecutionMapper;
import com.cloudflow.workflow.mapper.WfTaskActionLogMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.form.FormPermissionProjector;
import com.cloudflow.workflow.service.form.FormSchemaValidator;
import com.cloudflow.workflow.service.integration.WorkflowDirectoryService;
import com.cloudflow.workflow.service.launch.InstanceLinkService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 审批中心 BFF 聚合查询服务（单接口一次拼装办理抽屉全量视图，消除前端瀑布流并发请求）。
 */
@Service
@RequiredArgsConstructor
public class ApprovalQueryService {

    private final ApprovalQueryMapper approvalQueryMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfDefinitionVersionMapper versionMapper;
    private final WfFormVersionMapper formVersionMapper;
    private final WfTaskMapper taskMapper;
    private final WfNodeExecutionMapper nodeExecutionMapper;
    private final WfTaskActionLogMapper actionLogMapper;
    private final WfCountersignGroupMapper countersignGroupMapper;
    private final WfCountersignVoteMapper countersignVoteMapper;
    private final WfCopyRecordMapper copyRecordMapper;
    private final GraphCompiler graphCompiler;
    private final RewindPlanner rewindPlanner;
    private final FormSchemaValidator formSchemaValidator;
    private final FormPermissionProjector permissionProjector;
    private final InstanceLinkService instanceLinkService;
    private final SecondaryVerifyService secondaryVerifyService;
    private final WorkflowDirectoryService directoryService;
    private final BusinessTypeRegistry businessTypeRegistry;
    private final ObjectMapper objectMapper;

    public TaskListResponseVO queryTaskList(Long tenantId, Long userId, TaskListQuery query) {
        TaskListQuery q = query != null ? query : new TaskListQuery();
        String tab = q.getTab() != null ? q.getTab().trim().toUpperCase(Locale.ROOT) : "TODO";
        int pageNum = q.getPageNum() != null ? Math.max(1, q.getPageNum()) : 1;
        int pageSize = q.getPageSize() != null ? Math.min(100, Math.max(1, q.getPageSize())) : 20;
        Page<ApprovalTaskItemVO> pageReq = new Page<>(pageNum, pageSize);

        IPage<ApprovalTaskItemVO> pageData = switch (tab) {
            case "DONE" -> approvalQueryMapper.selectDonePage(pageReq, tenantId, userId, q);
            case "INITIATED" -> approvalQueryMapper.selectInitiatedPage(pageReq, tenantId, userId, q);
            case "CC" -> approvalQueryMapper.selectCcPage(pageReq, tenantId, userId, q);
            case "DRAFTS" -> approvalQueryMapper.selectDraftPage(pageReq, tenantId, userId, q);
            default -> approvalQueryMapper.selectTodoPage(pageReq, tenantId, userId, q);
        };

        for (ApprovalTaskItemVO item : pageData.getRecords()) {
            enrichTaskItem(item);
        }

        TabCountsVO counts = approvalQueryMapper.selectTabCounts(tenantId, userId);
        TaskListResponseVO response = new TaskListResponseVO();
        response.setCounts(counts != null ? counts : new TabCountsVO());
        response.setPage(PageResult.build(pageData));
        return response;
    }

    public InnerContractModels.WorkplacePendingVO getWorkplacePendingSummary(Long tenantId, Long userId, int limit) {
        int safeLimit = Math.min(20, Math.max(1, limit));
        TabCountsVO counts = approvalQueryMapper.selectTabCounts(tenantId, userId);
        List<InnerContractModels.PendingTaskBrief> items =
                approvalQueryMapper.selectWorkplacePendingItems(tenantId, userId, safeLimit);
        InnerContractModels.WorkplacePendingVO vo = new InnerContractModels.WorkplacePendingVO();
        vo.setPendingCount(counts != null ? (int) counts.getTodoCount() : 0);
        vo.setOverdueCount(counts != null ? (int) counts.getTimeoutCount() : 0);
        vo.setUrgentCount(counts != null ? (int) counts.getUrgentCount() : 0);
        vo.setItems(items != null ? items : List.of());
        return vo;
    }

    /**
     * 通过 taskId 反查并加载工作台抽屉（支持钉钉/飞书/企微深链 /workflow/task/{taskId}）。
     */
    public ApprovalWorkspaceVO getWorkspaceByTask(Long tenantId, Long userId, String taskId) {
        WfTask task = taskMapper.selectByTenantAndId(tenantId, taskId);
        if (task == null) {
            throw WorkflowException.notFound("审批任务不存在: " + taskId);
        }
        return getWorkspace(tenantId, userId, task.getInstanceId(), taskId);
    }

    /**
     * 单接口聚合办理工作台 BFF。
     */
    public ApprovalWorkspaceVO getWorkspace(Long tenantId, Long userId, String instanceId, String requestedTaskId) {
        WfInstance instance = instanceMapper.selectByTenantAndId(tenantId, instanceId);
        if (instance == null) {
            throw WorkflowException.notFound("流程实例不存在: " + instanceId);
        }
        boolean isAdmin = directoryService.isAdmin(tenantId, userId);
        List<WfTask> allTasks = taskMapper.selectByInstanceAndStatus(tenantId, instanceId, null);
        List<WfTaskActionLog> logs = actionLogMapper.selectByInstanceId(tenantId, instanceId);
        List<WfNodeExecution> executions = nodeExecutionMapper.selectByInstanceId(tenantId, instanceId);

        assertReadable(tenantId, userId, isAdmin, instance, allTasks, logs);

        WfTask currentTask = resolveCurrentUserTask(userId, requestedTaskId, allTasks);
        if (currentTask != null && currentTask.getReadAt() == null) {
            taskMapper.markReadIfNull(tenantId, currentTask.getTaskId(), LocalDateTime.now());
        }

        WfDefinitionVersion version = versionMapper.selectByTenantAndId(tenantId, instance.getDefinitionVersionId());
        CompiledGraph graph = version != null ? graphCompiler.compile(version.getGraphJson()) : null;
        FormSchemaDsl schema = loadFormSchema(tenantId, instance.getFormId(), instance.getFormVersionNo());

        String permNodeKey = currentTask != null ? currentTask.getNodeKey() : FormPermissionProjector.START_NODE_KEY;
        Map<String, FieldPermissionVO> fieldPerms = permissionProjector.resolvePermissions(
                tenantId, instance.getDefinitionVersionId(), permNodeKey, schema, false);
        Map<String, Object> rawFormData = readMap(instance.getFormDataJson());
        Map<String, Object> rawBizVars = readMap(instance.getBusinessVarsJson());
        Map<String, Object> projectedFormData = permissionProjector.projectData(rawFormData, fieldPerms);

        ApprovalWorkspaceVO vo = new ApprovalWorkspaceVO();
        vo.setInstance(buildInstanceSummary(tenantId, instance));
        vo.setBusinessCard(buildBusinessCard(instance, rawBizVars, projectedFormData));
        vo.setFormSchema(schema);
        vo.setFormData(projectedFormData);
        vo.setFieldPermissions(fieldPerms);
        vo.setAttachments(extractAttachments(schema, projectedFormData));
        vo.setLinkedInstances(instanceLinkService.listBidirectionalLinks(tenantId, instanceId));
        if (graph != null) {
            vo.setGraph(graph.getDsl());
        }

        if (currentTask != null) {
            NodeDef currNode = graph != null ? graph.node(currentTask.getNodeKey()) : null;
            vo.setCurrentTask(buildCurrentTaskVO(currentTask, currNode));
            vo.setVerification(buildVerificationReq(tenantId, userId, currNode));
            vo.setRewindTargets(rewindPlanner.listRewindTargets(executions, currentTask.getNodeKey()));
            if (currentTask.getCountersignGroupId() != null) {
                vo.setCountersign(buildCountersignProgress(tenantId, currentTask.getCountersignGroupId()));
            }
        }
        computeAllowedActions(vo, instance, currentTask, userId, isAdmin, graph);
        populateExecutionViews(tenantId, vo, executions, logs);
        return vo;
    }

    private void assertReadable(Long tenantId, Long userId, boolean isAdmin, WfInstance inst,
                                List<WfTask> tasks, List<WfTaskActionLog> logs) {
        if (isAdmin || Objects.equals(inst.getStartUserId(), userId)) {
            return;
        }
        for (WfTask t : tasks) {
            if (Objects.equals(t.getAssigneeId(), userId) || Objects.equals(t.getProxyUserId(), userId)) {
                return;
            }
        }
        for (WfTaskActionLog l : logs) {
            if (Objects.equals(l.getOperatorId(), userId) || Objects.equals(l.getOnBehalfOfUserId(), userId)) {
                return;
            }
        }
        if (copyRecordMapper.countByInstanceAndUser(tenantId, inst.getInstanceId(), userId) > 0L) {
            return;
        }
        throw WorkflowException.permissionDenied("您无权查看该审批单据");
    }

    private WfTask resolveCurrentUserTask(Long userId, String requestedTaskId, List<WfTask> tasks) {
        if (requestedTaskId != null && !requestedTaskId.isBlank()) {
            for (WfTask t : tasks) {
                if (requestedTaskId.equals(t.getTaskId()) && "TODO".equals(t.getStatus())
                        && (Objects.equals(t.getAssigneeId(), userId) || Objects.equals(t.getProxyUserId(), userId))) {
                    return t;
                }
            }
        }
        for (WfTask t : tasks) {
            if ("TODO".equals(t.getStatus())
                    && (Objects.equals(t.getAssigneeId(), userId) || Objects.equals(t.getProxyUserId(), userId))) {
                return t;
            }
        }
        return null;
    }

    private void computeAllowedActions(ApprovalWorkspaceVO vo, WfInstance inst, WfTask task,
                                       Long userId, boolean isAdmin, CompiledGraph graph) {
        Set<String> actions = new LinkedHashSet<>();
        boolean running = InstanceStatus.RUNNING.name().equals(inst.getStatus());
        boolean paused = InstanceStatus.PAUSED.name().equals(inst.getStatus());

        if (running && task != null && "TODO".equals(task.getStatus())) {
            NodeDef node = graph != null ? graph.node(task.getNodeKey()) : null;
            NodeConfig cfg = node != null && node.getConfig() != null ? node.getConfig() : new NodeConfig();
            NodeActionsConfig actCfg = cfg.getActions() != null ? cfg.getActions() : new NodeActionsConfig();

            if (TaskKind.HANDLING.name().equals(task.getTaskKind())) {
                actions.add("COMPLETE_HANDLING");
                if (Boolean.TRUE.equals(cfg.getAllowReturnForSupplement())) {
                    actions.add("REJECT");
                    vo.getAllowedRejectStrategies().add("TO_INITIATOR");
                }
                actions.add("TRANSFER");
            } else if (TaskKind.CONSULT.name().equals(task.getTaskKind())) {
                actions.add("APPROVE");
            } else {
                actions.add("APPROVE");
                if (Boolean.TRUE.equals(actCfg.getAllowReject())) {
                    actions.add("REJECT");
                    vo.setAllowedRejectStrategies(actCfg.getRejectStrategies() != null
                            ? actCfg.getRejectStrategies() : List.of("TO_INITIATOR", "TERMINATE"));
                }
                if (Boolean.TRUE.equals(actCfg.getAllowTransfer())) {
                    actions.add("TRANSFER");
                }
                if (Boolean.TRUE.equals(actCfg.getAllowConsult())) {
                    actions.add("CONSULT");
                }
                if (Boolean.TRUE.equals(actCfg.getAllowAddSign())) {
                    actions.add("ADD_SIGN");
                }
                if (Boolean.TRUE.equals(actCfg.getAllowRemoveSign()) && task.getCountersignGroupId() != null) {
                    actions.add("REMOVE_SIGN");
                }
            }
        }
        if (running && Objects.equals(inst.getStartUserId(), userId)) {
            actions.add("URGE");
            boolean allowWithdraw = graph == null || graph.getDsl().getSettings() == null
                    || !Boolean.FALSE.equals(graph.getDsl().getSettings().getAllowInitiatorWithdraw());
            if (allowWithdraw) {
                actions.add("WITHDRAW");
            }
        }
        if (isAdmin) {
            if (running) {
                actions.add("PAUSE");
                actions.add("TERMINATE");
            } else if (paused) {
                actions.add("RESUME");
                actions.add("TERMINATE");
            }
        }
        actions.add("COMMENT");
        vo.setAllowedActions(new ArrayList<>(actions));
    }

    private void populateExecutionViews(Long tenantId, ApprovalWorkspaceVO vo,
                                        List<WfNodeExecution> executions, List<WfTaskActionLog> logs) {
        Set<String> completedNodes = new LinkedHashSet<>();
        Set<String> activeNodes = new LinkedHashSet<>();
        Set<String> rejectedNodes = new LinkedHashSet<>();

        int order = 0;
        for (WfNodeExecution e : executions) {
            if ("COMPLETED".equals(e.getStatus())) {
                completedNodes.add(e.getNodeKey());
            } else if ("RUNNING".equals(e.getStatus())) {
                activeNodes.add(e.getNodeKey());
            } else if ("FAILED".equals(e.getStatus())) {
                rejectedNodes.add(e.getNodeKey());
            }

            WaterfallItemVO wf = new WaterfallItemVO();
            wf.setNodeKey(e.getNodeKey());
            wf.setNodeName(e.getNodeName());
            wf.setNodeType(e.getNodeType());
            wf.setExecutorName(e.getExecutorName());
            wf.setStatus(e.getStatus());
            long total = e.getDurationMs() != null ? e.getDurationMs()
                    : (e.getStartTime() != null ? Duration.between(e.getStartTime(), LocalDateTime.now()).toMillis() : 0L);
            wf.setTotalMs(Math.max(0L, total));
            wf.setWaitMs(Math.max(0L, total / 2L));
            wf.setHandleMs(Math.max(0L, total - wf.getWaitMs()));
            wf.setStartTime(e.getStartTime());
            wf.setEndTime(e.getEndTime());
            vo.getWaterfall().add(wf);

            if ("START".equals(e.getNodeType()) || "APPROVAL".equals(e.getNodeType())
                    || "HANDLING".equals(e.getNodeType()) || "END".equals(e.getNodeType())) {
                order++;
                String deptName = "系统引擎";
                if (e.getExecutorId() != null) {
                    DirectoryUserVO u = directoryService.getUser(tenantId, e.getExecutorId());
                    deptName = u != null && u.getDeptName() != null ? u.getDeptName() : "直属部门";
                }
                SwimlaneItemVO lane = new SwimlaneItemVO();
                lane.setLaneId(deptName);
                lane.setLaneName(deptName);
                lane.setNodeKey(e.getNodeKey());
                lane.setNodeName(e.getNodeName());
                lane.setNodeType(e.getNodeType());
                lane.setAssigneeName(e.getExecutorName() != null ? e.getExecutorName() : "待分配");
                lane.setStatus(e.getStatus());
                lane.setDurationMs(wf.getTotalMs());
                lane.setOrder(order);
                vo.getSwimlanes().add(lane);
            }
        }
        vo.setCompletedNodeKeys(new ArrayList<>(completedNodes));
        vo.setActiveNodeKeys(new ArrayList<>(activeNodes));
        vo.setRejectedNodeKeys(new ArrayList<>(rejectedNodes));

        for (WfTaskActionLog log : logs) {
            if (ActionType.COMMENT.name().equals(log.getActionType())) {
                CommentItemVO c = new CommentItemVO();
                c.setActionId(log.getActionId());
                c.setOperatorId(log.getOperatorId());
                c.setOperatorName(log.getOperatorName());
                c.setContent(log.getComment());
                c.setCreateTime(log.getCreateTime());
                vo.getComments().add(c);
                continue;
            }
            TrailStepVO step = new TrailStepVO();
            step.setActionId(log.getActionId());
            step.setTaskId(log.getTaskId());
            step.setNodeKey(log.getNodeKey());
            step.setNodeName(log.getNodeName());
            step.setActionType(log.getActionType());
            step.setActionLabel(resolveActionLabel(log.getActionType()));
            step.setStatus(log.getActionType().contains("REJECT") ? "REJECTED" : "COMPLETED");
            step.setOperatorId(log.getOperatorId());
            step.setOperatorName(log.getOperatorName());
            step.setOnBehalfOfUserId(log.getOnBehalfOfUserId());
            step.setOnBehalfOfUserName(log.getOnBehalfOfUserName());
            step.setComment(log.getComment());
            step.setSignatureFileId(log.getSignatureFileId());
            step.setVerifiedMode(log.getVerifiedMode());
            step.setSourceChannel(log.getSourceChannel());
            step.setDurationMs(log.getDurationMs());
            step.setCreateTime(log.getCreateTime());
            vo.getTrail().add(step);
        }
    }

    private InstanceSummaryVO buildInstanceSummary(Long tenantId, WfInstance i) {
        InstanceSummaryVO vo = new InstanceSummaryVO();
        vo.setInstanceId(i.getInstanceId());
        vo.setDefinitionId(i.getDefinitionId());
        vo.setDefinitionVersionId(i.getDefinitionVersionId());
        vo.setProcessKey(i.getProcessKey());
        vo.setProcessNo(i.getProcessNo());
        vo.setProcessName(i.getProcessName());
        vo.setTitle(i.getTitle());
        vo.setStatus(i.getStatus());
        vo.setPriority(i.getPriority());
        vo.setStartUserId(i.getStartUserId());
        vo.setStartUserName(i.getStartUserName());
        vo.setStartDeptId(i.getStartDeptId());
        if (i.getStartDeptId() != null) {
            com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO dept =
                    directoryService.getDept(tenantId, i.getStartDeptId());
            vo.setStartDeptName(dept != null ? dept.getDeptName() : null);
        }
        vo.setStarterLeft(i.getStarterLeft());
        vo.setCurrentNodeKeys(i.getCurrentNodeKeys());
        vo.setCurrentNodeNames(i.getCurrentNodeNames());
        vo.setStartTime(i.getStartTime());
        vo.setEndTime(i.getEndTime());
        vo.setDurationMs(i.getDurationMs());
        return vo;
    }

    private CurrentTaskVO buildCurrentTaskVO(WfTask t, NodeDef node) {
        CurrentTaskVO vo = new CurrentTaskVO();
        vo.setTaskId(t.getTaskId());
        vo.setNodeKey(t.getNodeKey());
        vo.setNodeName(t.getNodeName());
        vo.setTaskKind(t.getTaskKind());
        vo.setSignMode(t.getSignMode());
        vo.setStatus(t.getStatus());
        vo.setAssigneeId(t.getAssigneeId());
        vo.setAssigneeName(t.getAssigneeName());
        vo.setProxyUserId(t.getProxyUserId());
        vo.setProxyUserName(t.getProxyUserName());
        vo.setIsTimeout(t.getIsTimeout());
        vo.setSlaLevel(t.getSlaLevel());
        vo.setCreateTime(t.getCreateTime());
        vo.setDueTime(t.getDueTime());
        vo.setSlaPercentUsed(computeSlaPercent(t.getCreateTime(), t.getDueTime()));
        if (node != null && node.getConfig() != null) {
            NodeConfig cfg = node.getConfig();
            if (cfg.getActions() != null) {
                vo.setCommentRequiredOnApprove(cfg.getActions().getCommentRequiredOnApprove());
                vo.setCommentRequiredOnReject(cfg.getActions().getCommentRequiredOnReject());
            }
            if (cfg.getRequiredFields() != null) {
                vo.setHandlingRequiredFields(cfg.getRequiredFields());
            }
            vo.setVoucherHint(cfg.getVoucherHint());
        }
        return vo;
    }

    private VerificationRequirementVO buildVerificationReq(Long tenantId, Long userId, NodeDef node) {
        VerificationRequirementVO vo = new VerificationRequirementVO();
        if (node == null || node.getConfig() == null) {
            return vo;
        }
        NodeConfig cfg = node.getConfig();
        boolean requireSig = Boolean.TRUE.equals(cfg.getRequireSignature())
                || (cfg.getVerification() != null && Boolean.TRUE.equals(cfg.getVerification().getRequireSignature()));
        boolean allowReuse = cfg.getVerification() == null
                || !Boolean.FALSE.equals(cfg.getVerification().getAllowReuseSignature());
        vo.setRequireSignature(requireSig);
        vo.setAllowReuseSignature(allowReuse);
        if (requireSig && allowReuse) {
            SignatureVO last = secondaryVerifyService.getMyLastSignature(tenantId, userId);
            vo.setLastSignatureFileId(last.getFileId());
        }
        if (cfg.getVerification() != null && cfg.getVerification().getSecondaryAuth() != null) {
            vo.setSecondaryAuth(cfg.getVerification().getSecondaryAuth());
        }
        return vo;
    }

    private BusinessCardVO buildBusinessCard(WfInstance inst, Map<String, Object> bizVars, Map<String, Object> formData) {
        if (inst.getBusinessType() == null || inst.getBusinessType().isBlank()) {
            return null;
        }
        BusinessTypeDef def = businessTypeRegistry.find(inst.getBusinessType()).orElse(null);
        BusinessCardVO card = new BusinessCardVO();
        card.setBusinessType(def != null ? def.getCode() : inst.getBusinessType());
        card.setBusinessTypeLabel(def != null ? def.getDisplayName() : inst.getProcessName());
        card.setBusinessModule(def != null && def.getModule() != null ? def.getModule().toUpperCase(Locale.ROOT) : "WORKFLOW");
        card.setBusinessId(inst.getBusinessId());
        card.setBusinessNo(inst.getBusinessNo());
        if (def != null && def.getDetailRouteTemplate() != null && inst.getBusinessId() != null) {
            card.setDetailRoute(def.getDetailRouteTemplate().replace("{id}", String.valueOf(inst.getBusinessId())));
        }
        Map<String, Object> merged = new LinkedHashMap<>(bizVars);
        merged.putAll(formData);
        if (def != null && def.getSummaryFieldLabels() != null && !def.getSummaryFieldLabels().isEmpty()) {
            for (Map.Entry<String, String> entry : def.getSummaryFieldLabels().entrySet()) {
                Object val = merged.get(entry.getKey());
                if (val != null && !String.valueOf(val).isBlank()) {
                    SummaryFieldVO field = new SummaryFieldVO();
                    field.setKey(entry.getKey());
                    field.setLabel(entry.getValue());
                    field.setValue(String.valueOf(val));
                    card.getFields().add(field);
                }
            }
        }
        return card;
    }

    private CountersignProgressVO buildCountersignProgress(Long tenantId, String groupId) {
        WfCountersignGroup g = countersignGroupMapper.selectByTenantAndId(tenantId, groupId);
        if (g == null) {
            return null;
        }
        CountersignProgressVO vo = new CountersignProgressVO();
        vo.setGroupId(g.getGroupId());
        vo.setSignMode(g.getSignMode());
        vo.setPassPercent(g.getPassPercent());
        vo.setTotalCount(g.getTotalCount());
        vo.setVotedCount(g.getVotedCount());
        vo.setApproveCount(g.getApproveCount());
        vo.setRejectCount(g.getRejectCount());
        vo.setTotalWeight(g.getTotalWeight());
        vo.setApproveWeight(g.getApproveWeight());
        vo.setPassWeight(g.getPassWeight());
        vo.setStatus(g.getStatus());
        for (WfCountersignVote v : countersignVoteMapper.selectByGroupId(tenantId, groupId)) {
            CountersignVoteVO vvo = new CountersignVoteVO();
            vvo.setVoterId(v.getVoterId());
            vvo.setVoterName(v.getVoterName());
            vvo.setVoteResult(v.getVoteResult());
            vvo.setVoteWeight(v.getVoteWeight());
            vvo.setComment(v.getComment());
            vvo.setVoteTime(v.getVoteTime());
            vo.getVotes().add(vvo);
        }
        return vo;
    }

    private List<AttachmentVO> extractAttachments(FormSchemaDsl schema, Map<String, Object> formData) {
        List<AttachmentVO> list = new ArrayList<>();
        if (schema == null || formData == null) {
            return list;
        }
        for (FormItemDef item : formSchemaValidator.flattenInputItems(schema)) {
            String type = item.getType() != null ? item.getType().toLowerCase(Locale.ROOT) : "";
            if (!"file".equals(type) && !"image".equals(type) && !"upload_file".equals(type) && !"upload_image".equals(type)) {
                continue;
            }
            Object raw = formData.get(item.getId());
            if (raw instanceof Collection<?> col) {
                for (Object entry : col) {
                    AttachmentVO att = toAttachmentVO(item, entry);
                    if (att != null) {
                        list.add(att);
                    }
                }
            }
        }
        return list;
    }

    private AttachmentVO toAttachmentVO(FormItemDef item, Object entry) {
        if (entry == null) {
            return null;
        }
        AttachmentVO att = new AttachmentVO();
        att.setFieldPath(item.getId());
        att.setFieldLabel(item.getLabel());
        if (entry instanceof Map<?, ?> map) {
            Object fid = map.get("fileId") != null ? map.get("fileId") : map.get("id");
            if (fid == null) {
                return null;
            }
            att.setFileId(String.valueOf(fid));
            att.setFileName(map.get("fileName") != null ? String.valueOf(map.get("fileName")) : ("附件_" + fid));
            att.setExtension(map.get("extension") != null ? String.valueOf(map.get("extension")) : "");
            if (map.get("size") instanceof Number n) {
                att.setSize(n.longValue());
            }
        } else {
            att.setFileId(String.valueOf(entry));
            att.setFileName("附件_" + entry);
        }
        att.setDownloadUrl("/api/workflow/v2/forms/files/" + att.getFileId() + "/download");
        return att;
    }

    private void enrichTaskItem(ApprovalTaskItemVO item) {
        if (item.getBusinessType() != null) {
            BusinessTypeDef def = businessTypeRegistry.find(item.getBusinessType()).orElse(null);
            if (def != null) {
                item.setBusinessTypeLabel(def.getDisplayName());
                item.setBusinessModule(def.getModule() != null ? def.getModule().toUpperCase(Locale.ROOT) : "WORKFLOW");
            }
        } else {
            item.setBusinessModule("WORKFLOW");
        }
        item.setSlaPercentUsed(computeSlaPercent(item.getCreateTime(), item.getDueTime()));
    }

    private Integer computeSlaPercent(LocalDateTime start, LocalDateTime due) {
        if (start == null || due == null || !due.isAfter(start)) {
            return 0;
        }
        long total = Duration.between(start, due).toSeconds();
        long elapsed = Duration.between(start, LocalDateTime.now()).toSeconds();
        if (total <= 0L) {
            return 100;
        }
        return (int) Math.min(200L, Math.max(0L, (elapsed * 100L) / total));
    }

    private String resolveActionLabel(String code) {
        try {
            return ActionType.valueOf(code).getLabel();
        } catch (Exception ignored) {
            return code;
        }
    }

    private FormSchemaDsl loadFormSchema(Long tenantId, String formId, Integer formVersionNo) {
        if (formId == null || formId.isBlank()) {
            return new FormSchemaDsl();
        }
        WfFormVersion ver = formVersionNo != null
                ? formVersionMapper.selectByFormAndVersion(tenantId, formId, formVersionNo)
                : formVersionMapper.selectLatestByFormId(tenantId, formId);
        return ver != null ? formSchemaValidator.parse(ver.getSchemaJson()) : new FormSchemaDsl();
    }

    private Map<String, Object> readMap(String json) {
        if (json == null || json.isBlank()) {
            return new LinkedHashMap<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ignored) {
            return new LinkedHashMap<>();
        }
    }
}
