package com.cloudflow.workflow.engine.executor;

import com.cloudflow.common.message.constant.MessageCategory;
import com.cloudflow.common.message.constant.MessageChannelType;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfAgentRule;
import com.cloudflow.workflow.domain.entity.WfCountersignGroup;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.entity.WfTaskActionLog;
import com.cloudflow.workflow.domain.entity.WfTaskCandidate;
import com.cloudflow.workflow.domain.enums.ActionType;
import com.cloudflow.workflow.domain.enums.DedupMode;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.domain.enums.SignMode;
import com.cloudflow.workflow.domain.enums.TaskKind;
import com.cloudflow.workflow.domain.enums.TaskStatus;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.countersign.CountersignEngine;
import com.cloudflow.workflow.engine.gateway.GatewayCoordinator;
import com.cloudflow.workflow.engine.governance.GovernancePolicy;
import com.cloudflow.workflow.engine.participant.DedupPolicy;
import com.cloudflow.workflow.engine.participant.ParticipantResolver;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfAgentRuleMapper;
import com.cloudflow.workflow.mapper.WfTaskActionLogMapper;
import com.cloudflow.workflow.mapper.WfTaskCandidateMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.integration.WorkflowDirectoryService;
import com.cloudflow.workflow.service.integration.WorkflowNotificationService;
import com.cloudflow.workflow.service.sla.SlaClockCalculator;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 审批节点执行器（统一支持单人/或签/会签/比例签/顺序签/权重票签、4种同人去重、自审策略、空审批人策略、个人代理与工作日历SLA）。
 */
@Component
@RequiredArgsConstructor
public class ApprovalNodeExecutor implements NodeExecutor {

    private final ParticipantResolver participantResolver;
    private final DedupPolicy dedupPolicy;
    private final CountersignEngine countersignEngine;
    private final GatewayCoordinator gatewayCoordinator;
    private final GovernancePolicy governancePolicy;
    private final SlaClockCalculator slaClockCalculator;
    private final WorkflowDirectoryService directoryService;
    private final WorkflowNotificationService notificationService;
    private final WfTaskMapper taskMapper;
    private final WfTaskActionLogMapper actionLogMapper;
    private final WfTaskCandidateMapper candidateMapper;
    private final WfAgentRuleMapper agentRuleMapper;
    private final ObjectMapper objectMapper;

    @Override
    public NodeType supportedType() {
        return NodeType.APPROVAL;
    }

    @Override
    public ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey) {
        WfInstance instance = ctx.getInstance();
        NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();

        // 多入边自由汇聚检查
        if (ctx.getGraph().incomingEdges(node.getId()).size() >= 2) {
            boolean released = gatewayCoordinator.arriveAndCheckRelease(
                    instance.getTenantId(), instance.getInstanceId(), node.getId(), incomingBranchKey, cfg.getJoinStrategy());
            if (!released) {
                return ExecutionOutcome.waitHere();
            }
        }

        // 合并发起自选候选人
        Map<String, List<Long>> selectedMap = mergeStoredInitiatorSelected(instance, node.getId(), ctx.getInitiatorSelected());
        List<Long> assignees = participantResolver.resolve(
                instance.getTenantId(), node, instance.getStartUserId(), instance.getStartDeptId(),
                ctx.mergedVariables(), selectedMap, ctx.getGovernance());

        // 自审策略处理
        assignees = applySelfApprovalPolicy(ctx, node, cfg, assignees);

        // 空审批人兜底策略
        if (assignees.isEmpty()) {
            return handleEmptyAssignees(ctx, node, execution, cfg);
        }

        // 全局同人自动去重
        DedupMode dedupMode = ctx.getGraph().getDsl().getSettings() != null
                ? DedupMode.parseOrDefault(ctx.getGraph().getDsl().getSettings().getDedupMode(), DedupMode.NONE)
                : DedupMode.NONE;
        List<Long> historyOperators = actionLogMapper.selectApprovedOperatorsByInstance(
                instance.getTenantId(), instance.getInstanceId());
        Long prevApprover = historyOperators.isEmpty() ? null : historyOperators.get(historyOperators.size() - 1);
        Set<Long> historySet = new LinkedHashSet<>(historyOperators);
        Set<Long> upcomingSet = dedupMode == DedupMode.KEEP_LAST
                ? resolveUpcomingApprovers(ctx, node, selectedMap) : Set.of();

        if (dedupPolicy.shouldAutoSkip(dedupMode, node, assignees, prevApprover, historySet, upcomingSet)) {
            recordAutoLog(instance, node, ActionType.AUTO_SKIP, assignees.get(0),
                    "命中全流程去重规则(" + dedupMode.getLabel() + ")自动跳过");
            return ExecutionOutcome.proceed(ctx.getGraph().outgoingEdges(node.getId()));
        }

        SignMode signMode = SignMode.parseOrDefault(cfg.getSignMode(),
                assignees.size() > 1 ? SignMode.ALL : SignMode.SINGLE);
        if (assignees.size() == 1 && signMode != SignMode.WEIGHT) {
            signMode = SignMode.SINGLE;
        }

        String groupId = null;
        List<Long> taskTargets = assignees;
        if (signMode.isCountersignGroup()) {
            WfCountersignGroup group = countersignEngine.createGroup(instance, node, signMode, assignees);
            groupId = group.getGroupId();
            if (signMode == SignMode.SEQUENTIAL) {
                taskTargets = List.of(assignees.get(0));
            }
        }

        createTasks(ctx, node, execution, cfg, TaskKind.NORMAL, signMode, groupId, taskTargets);
        return ExecutionOutcome.waitHere();
    }

    public List<WfTask> createTasks(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, NodeConfig cfg,
                                    TaskKind kind, SignMode signMode, String countersignGroupId, List<Long> assignees) {
        WfInstance instance = ctx.getInstance();
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime dueTime = null;
        if (cfg.getSla() != null && Boolean.TRUE.equals(cfg.getSla().getEnabled())
                && cfg.getSla().getDurationMinutes() != null && cfg.getSla().getDurationMinutes() > 0) {
            dueTime = slaClockCalculator.calculateDueTime(
                    now, cfg.getSla().getDurationMinutes(), cfg.getSla().getCalendarMode(), instance.getStartUserId());
        }

        boolean forbidAgent = ctx.getGovernance() != null && Boolean.TRUE.equals(ctx.getGovernance().getForbidAgentApproval());
        List<WfTask> created = new ArrayList<>();
        Set<Long> notifyUsers = new LinkedHashSet<>();

        for (Long uid : assignees) {
            WfTask task = new WfTask();
            task.setTaskId("tsk_" + UUID.randomUUID().toString().replace("-", ""));
            task.setTenantId(instance.getTenantId());
            task.setInstanceId(instance.getInstanceId());
            task.setNodeExecutionId(execution != null ? execution.getExecutionId() : null);
            task.setNodeKey(node.getId());
            task.setNodeName(node.getTitle());
            task.setTaskKind(kind == TaskKind.HANDLING ? TaskKind.HANDLING.name()
                    : (countersignGroupId != null ? TaskKind.COUNTERSIGN.name() : kind.name()));
            task.setSignMode(signMode != null ? signMode.name() : SignMode.SINGLE.name());
            task.setCountersignGroupId(countersignGroupId);
            task.setAssigneeId(uid);
            task.setAssigneeName(directoryService.getUserDisplayName(instance.getTenantId(), uid));
            task.setStatus(TaskStatus.TODO.name());
            task.setPriority(instance.getPriority() != null ? instance.getPriority() : "NORMAL");
            task.setCreateTime(now);
            task.setDueTime(dueTime);
            task.setNextCheckTime(dueTime != null ? dueTime : now.plusHours(24));
            task.setSlaLevel(0);
            task.setIsTimeout(0);

            // 自动匹配生效中的个人审批代理规则
            if (!forbidAgent) {
                applyActiveAgentRule(task, instance.getDefinitionId(), ctx.getGovernance(), now);
            }
            taskMapper.insert(task);
            created.add(task);
            instance.setTaskCount((instance.getTaskCount() == null ? 0 : instance.getTaskCount()) + 1);

            notifyUsers.add(uid);
            if (task.getProxyUserId() != null) {
                notifyUsers.add(task.getProxyUserId());
            }
            notificationService.publishImCardSyncInTx(
                    instance.getTenantId(), "TASK_CREATED", instance.getInstanceId(), task.getTaskId(), notifyUsers);
            notificationService.sendInAppNotification(
                    instance.getTenantId(), List.of(task.getProxyUserId() != null ? task.getProxyUserId() : uid),
                    "待审批：" + instance.getTitle(),
                    "您有新的审批任务「" + node.getTitle() + "」，发起人：" + instance.getStartUserName(),
                    MessageCategory.TODO, instance.getInstanceId(),
                    "/workflow/task/" + task.getTaskId(), List.of(MessageChannelType.INTERNAL));
        }

        ctx.getWsNotifyUsers().addAll(notifyUsers);
        notificationService.pushTaskChangedWs(notifyUsers, instance.getInstanceId(),
                created.isEmpty() ? null : created.get(0).getTaskId(), "TASK_CREATED",
                instance.getBusinessType(), instance.getBusinessId());
        return created;
    }

    private void applyActiveAgentRule(WfTask task, String definitionId,
                                      com.cloudflow.workflow.domain.dsl.GovernanceContract governance,
                                      LocalDateTime now) {
        List<WfAgentRule> rules = agentRuleMapper.selectActiveForPrincipal(task.getTenantId(), task.getAssigneeId(), now);
        for (WfAgentRule rule : rules) {
            if (governancePolicy.isExcluded(governance, rule.getAgentUserId())) {
                continue;
            }
            if (ruleAppliesToDefinition(rule.getDefinitionIdsJson(), definitionId)) {
                task.setProxyUserId(rule.getAgentUserId());
                task.setProxyUserName(rule.getAgentUserName());
                task.setAgentRuleId(rule.getRuleId());
                return;
            }
        }
    }

    private boolean ruleAppliesToDefinition(String defIdsJson, String definitionId) {
        if (defIdsJson == null || defIdsJson.isBlank() || "[]".equals(defIdsJson.trim())) {
            return true;
        }
        try {
            List<String> ids = objectMapper.readValue(defIdsJson, new TypeReference<List<String>>() {});
            return ids.isEmpty() || ids.contains(definitionId);
        } catch (Exception ignored) {
            return true;
        }
    }

    private List<Long> applySelfApprovalPolicy(ExecutionContext ctx, NodeDef node, NodeConfig cfg, List<Long> assignees) {
        Long starterId = ctx.getInstance().getStartUserId();
        if (starterId == null || !assignees.contains(starterId)) {
            return assignees;
        }
        String policy = cfg.getSelfApprovalPolicy();
        if (ctx.getGovernance() != null && Boolean.TRUE.equals(ctx.getGovernance().getForbidSelfApproval())) {
            policy = "ESCALATE_LEADER";
        }
        if ("AUTO_PASS".equalsIgnoreCase(policy) && assignees.size() == 1) {
            return List.of();
        }
        if ("ESCALATE_LEADER".equalsIgnoreCase(policy)) {
            List<Long> filtered = new ArrayList<>();
            for (Long uid : assignees) {
                if (!Objects.equals(uid, starterId)) {
                    filtered.add(uid);
                }
            }
            if (!filtered.isEmpty()) {
                return filtered;
            }
            // 向上寻找更高一级主管
            List<com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO> chain =
                    directoryService.getDeptChain(ctx.getInstance().getTenantId(), ctx.getInstance().getStartDeptId());
            for (com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryDeptVO dept : chain) {
                if (dept.getLeaderUserId() != null && !Objects.equals(dept.getLeaderUserId(), starterId)
                        && !governancePolicy.isExcluded(ctx.getGovernance(), dept.getLeaderUserId())) {
                    return List.of(dept.getLeaderUserId());
                }
            }
            return filtered;
        }
        return assignees;
    }

    private ExecutionOutcome handleEmptyAssignees(ExecutionContext ctx, NodeDef node,
                                                  WfNodeExecution execution, NodeConfig cfg) {
        String policy = cfg.getEmptyAssigneePolicy() != null ? cfg.getEmptyAssigneePolicy() : "BLOCK";
        if ("AUTO_PASS".equalsIgnoreCase(policy) || "SKIP".equalsIgnoreCase(policy)
                || "AUTO_PASS".equalsIgnoreCase(cfg.getSelfApprovalPolicy())) {
            recordAutoLog(ctx.getInstance(), node, ActionType.AUTO_PASS, null, "审批人为空按配置自动通过");
            return ExecutionOutcome.proceed(ctx.getGraph().outgoingEdges(node.getId()));
        }
        if ("TRANSFER_ADMIN".equalsIgnoreCase(policy) || "ESCALATE_ADMIN".equalsIgnoreCase(policy)
                || "FALLBACK_ADMIN".equalsIgnoreCase(policy) || "ASSIGN_ADMIN".equalsIgnoreCase(policy)) {
            List<Long> fallbackAdmins = resolveFallbackAdmins(ctx);
            if (!fallbackAdmins.isEmpty()) {
                createTasks(ctx, node, execution, cfg, TaskKind.NORMAL,
                        fallbackAdmins.size() > 1 ? SignMode.ANY : SignMode.SINGLE, null, fallbackAdmins);
                return ExecutionOutcome.waitHere();
            }
        }
        throw WorkflowException.validationError("审批节点「" + node.getTitle() + "」未匹配到有效在职审批人，请检查组织架构或审批人配置");
    }

    public List<Long> resolveFallbackAdmins(ExecutionContext ctx) {
        Long tenantId = ctx.getInstance().getTenantId();
        Long starterId = ctx.getInstance().getStartUserId();
        boolean forbidSelf = ctx.getGovernance() != null && Boolean.TRUE.equals(ctx.getGovernance().getForbidSelfApproval());
        List<com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO> admins =
                directoryService.listUsersByRoleCodes(tenantId, List.of("admin"));
        List<Long> nonStarter = new ArrayList<>();
        List<Long> allAllowed = new ArrayList<>();
        for (com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO u : admins) {
            if (u.getUserId() == null || !u.isActive() || governancePolicy.isExcluded(ctx.getGovernance(), u.getUserId())) {
                continue;
            }
            allAllowed.add(u.getUserId());
            if (!Objects.equals(u.getUserId(), starterId)) {
                nonStarter.add(u.getUserId());
            }
        }
        if (!nonStarter.isEmpty()) {
            return List.of(nonStarter.get(0));
        }
        if (!forbidSelf && !allAllowed.isEmpty()) {
            return List.of(allAllowed.get(0));
        }
        return List.of();
    }

    private void recordAutoLog(WfInstance instance, NodeDef node, ActionType type, Long operatorId, String comment) {
        WfTaskActionLog log = new WfTaskActionLog();
        log.setActionId("act_" + UUID.randomUUID().toString().replace("-", ""));
        log.setTenantId(instance.getTenantId());
        log.setInstanceId(instance.getInstanceId());
        log.setNodeKey(node.getId());
        log.setNodeName(node.getTitle());
        log.setActionType(type.name());
        log.setOperatorId(operatorId);
        log.setOperatorName(operatorId != null
                ? directoryService.getUserDisplayName(instance.getTenantId(), operatorId) : "系统自动");
        log.setComment(comment);
        log.setVerifiedMode("NONE");
        log.setSourceChannel("SYSTEM");
        log.setCreateTime(LocalDateTime.now());
        actionLogMapper.insert(log);
    }

    private Map<String, List<Long>> mergeStoredInitiatorSelected(WfInstance instance, String nodeKey,
                                                                 Map<String, List<Long>> inMemory) {
        if (inMemory != null && inMemory.containsKey(nodeKey) && !inMemory.get(nodeKey).isEmpty()) {
            return inMemory;
        }
        List<WfTaskCandidate> stored = candidateMapper.selectByInstanceAndNode(
                instance.getTenantId(), instance.getInstanceId(), nodeKey, "INITIATOR_SELECTED");
        if (stored == null || stored.isEmpty()) {
            return inMemory;
        }
        List<Long> ids = new ArrayList<>();
        for (WfTaskCandidate c : stored) {
            ids.add(c.getUserId());
        }
        Map<String, List<Long>> merged = new java.util.LinkedHashMap<>();
        if (inMemory != null) {
            merged.putAll(inMemory);
        }
        merged.put(nodeKey, ids);
        return merged;
    }

    private Set<Long> resolveUpcomingApprovers(ExecutionContext ctx, NodeDef currentNode,
                                               Map<String, List<Long>> selectedMap) {
        Set<Long> upcoming = new LinkedHashSet<>();
        Set<String> visited = new LinkedHashSet<>();
        java.util.Deque<String> queue = new java.util.ArrayDeque<>();
        for (EdgeDef edge : ctx.getGraph().outgoingEdges(currentNode.getId())) {
            if (visited.add(edge.getTarget())) {
                queue.add(edge.getTarget());
            }
        }
        while (!queue.isEmpty()) {
            String nextId = queue.poll();
            NodeDef next = ctx.getGraph().node(nextId);
            if (next == null) {
                continue;
            }
            if (NodeType.parse(next.getType()) == NodeType.APPROVAL) {
                upcoming.addAll(participantResolver.resolve(
                        ctx.getInstance().getTenantId(), next, ctx.getInstance().getStartUserId(),
                        ctx.getInstance().getStartDeptId(), ctx.mergedVariables(), selectedMap, ctx.getGovernance()));
            }
            for (EdgeDef e : ctx.getGraph().outgoingEdges(nextId)) {
                if (visited.add(e.getTarget())) {
                    queue.add(e.getTarget());
                }
            }
        }
        return upcoming;
    }
}
