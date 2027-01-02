package com.cloudflow.workflow.engine.core;

import com.cloudflow.workflow.config.WorkflowProperties;
import com.cloudflow.workflow.domain.dsl.GovernanceContract;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfDefinitionVersion;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.entity.WfTask;
import com.cloudflow.workflow.domain.enums.InstanceStatus;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.engine.core.GraphCompiler.CompiledGraph;
import com.cloudflow.workflow.engine.executor.NodeExecutor;
import com.cloudflow.workflow.engine.executor.NodeExecutor.ExecutionOutcome;
import com.cloudflow.workflow.engine.governance.GovernancePolicy;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfCountersignGroupMapper;
import com.cloudflow.workflow.mapper.WfDefinitionVersionMapper;
import com.cloudflow.workflow.mapper.WfGatewayActivationMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.cloudflow.workflow.mapper.WfNodeExecutionMapper;
import com.cloudflow.workflow.mapper.WfTaskCandidateMapper;
import com.cloudflow.workflow.mapper.WfTaskMapper;
import com.cloudflow.workflow.service.callback.OutboxLifecyclePublisher;
import com.cloudflow.workflow.service.integration.WorkflowNotificationService;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 工作流 v2 核心推进引擎（100% 领域无关，统一驱动 13 类正交 NodeExecutor 与终态 Outbox 闭环）。
 */
@Slf4j
@Component
public class ExecutionEngine {

    private final Map<NodeType, NodeExecutor> executorMap = new EnumMap<>(NodeType.class);
    private final GraphCompiler graphCompiler;
    private final InstanceStateMachine stateMachine;
    private final GovernancePolicy governancePolicy;
    private final WorkflowProperties properties;
    private final WfDefinitionVersionMapper versionMapper;
    private final WfInstanceMapper instanceMapper;
    private final WfNodeExecutionMapper nodeExecutionMapper;
    private final WfTaskMapper taskMapper;
    private final WfTaskCandidateMapper candidateMapper;
    private final WfCountersignGroupMapper countersignGroupMapper;
    private final WfGatewayActivationMapper gatewayActivationMapper;
    private final OutboxLifecyclePublisher outboxLifecyclePublisher;
    private final WorkflowNotificationService notificationService;
    private final ObjectMapper objectMapper;

    public ExecutionEngine(List<NodeExecutor> executors,
                           GraphCompiler graphCompiler,
                           InstanceStateMachine stateMachine,
                           GovernancePolicy governancePolicy,
                           WorkflowProperties properties,
                           WfDefinitionVersionMapper versionMapper,
                           WfInstanceMapper instanceMapper,
                           WfNodeExecutionMapper nodeExecutionMapper,
                           WfTaskMapper taskMapper,
                           WfTaskCandidateMapper candidateMapper,
                           WfCountersignGroupMapper countersignGroupMapper,
                           WfGatewayActivationMapper gatewayActivationMapper,
                           OutboxLifecyclePublisher outboxLifecyclePublisher,
                           WorkflowNotificationService notificationService,
                           ObjectMapper objectMapper) {
        for (NodeExecutor executor : executors) {
            executorMap.put(executor.supportedType(), executor);
        }
        this.graphCompiler = graphCompiler;
        this.stateMachine = stateMachine;
        this.governancePolicy = governancePolicy;
        this.properties = properties;
        this.versionMapper = versionMapper;
        this.instanceMapper = instanceMapper;
        this.nodeExecutionMapper = nodeExecutionMapper;
        this.taskMapper = taskMapper;
        this.candidateMapper = candidateMapper;
        this.countersignGroupMapper = countersignGroupMapper;
        this.gatewayActivationMapper = gatewayActivationMapper;
        this.outboxLifecyclePublisher = outboxLifecyclePublisher;
        this.notificationService = notificationService;
        this.objectMapper = objectMapper;
    }

    public ExecutionContext buildContext(WfInstance instance, Long operatorId, String operatorName, String comment) {
        WfDefinitionVersion version = versionMapper.selectByTenantAndId(
                instance.getTenantId(), instance.getDefinitionVersionId());
        if (version == null) {
            throw WorkflowException.notFound("流程定义版本不存在: " + instance.getDefinitionVersionId());
        }
        CompiledGraph graph = graphCompiler.compile(version.getGraphJson());
        GovernanceContract governance = governancePolicy.parse(instance.getGovernanceJson());

        ExecutionContext ctx = new ExecutionContext();
        ctx.setInstance(instance);
        ctx.setGraph(graph);
        ctx.setGovernance(governance);
        ctx.setFormData(readMap(instance.getFormDataJson()));
        ctx.setBusinessVars(readMap(instance.getBusinessVarsJson()));
        ctx.setEngineState(readMap(instance.getEngineStateJson()));
        ctx.setOperatorId(operatorId);
        ctx.setOperatorName(operatorName);
        ctx.setComment(comment);
        return ctx;
    }

    /**
     * 进入指定节点并递归推进直至遇到人工等待节点、定时节点、汇聚等待或流程终态。
     */
    public void enterNode(ExecutionContext ctx, String nodeId, String incomingBranchKey) {
        if (ctx.getDepth() > properties.maxExecutionDepth()) {
            throw WorkflowException.invalidState("流程执行深度超过上限(" + properties.maxExecutionDepth() + ")，可能存在环路");
        }
        ctx.setDepth(ctx.getDepth() + 1);

        NodeDef node = ctx.getGraph().node(nodeId);
        if (node == null) {
            throw WorkflowException.invalidState("目标流程节点不存在: " + nodeId);
        }
        NodeType nodeType = NodeType.parse(node.getType());
        NodeExecutor executor = executorMap.get(nodeType);
        if (executor == null) {
            throw WorkflowException.invalidState("未注册的节点执行器: " + node.getType());
        }

        WfInstance instance = ctx.getInstance();
        int nextAttempt = nodeExecutionMapper.selectMaxAttemptNo(instance.getTenantId(), instance.getInstanceId(), node.getId()) + 1;
        WfNodeExecution exec = new WfNodeExecution();
        exec.setTenantId(instance.getTenantId());
        exec.setInstanceId(instance.getInstanceId());
        exec.setProcessKey(instance.getProcessKey());
        exec.setNodeKey(node.getId());
        exec.setNodeName(node.getTitle());
        exec.setNodeType(nodeType.name());
        exec.setAttemptNo(nextAttempt);
        exec.setStatus("RUNNING");
        exec.setExecutorId(ctx.getOperatorId());
        exec.setExecutorName(ctx.getOperatorName());
        exec.setStartTime(LocalDateTime.now());
        exec.setRetryCount(0);
        nodeExecutionMapper.insert(exec);

        instance.setNodeCount((instance.getNodeCount() == null ? 0 : instance.getNodeCount()) + 1);

        ExecutionOutcome outcome = executor.execute(ctx, node, exec, incomingBranchKey);
        if (outcome.terminated()) {
            markNodeExecutionCompleted(exec, "COMPLETED");
            InstanceStatus endStatus = InstanceStatus.parse(outcome.endStatus());
            completeInstance(ctx, endStatus != null ? endStatus : InstanceStatus.PASSED, ctx.getComment(), null);
            return;
        }
        if (outcome.waitForExternal()) {
            refreshInstanceActiveNodes(ctx);
            return;
        }
        markNodeExecutionCompleted(exec, "COMPLETED");
        List<EdgeDef> nextEdges = outcome.nextEdges();
        if (nextEdges == null || nextEdges.isEmpty()) {
            completeInstance(ctx, InstanceStatus.PASSED, ctx.getComment(), null);
            return;
        }
        for (EdgeDef edge : nextEdges) {
            String branchKey = edge.getId() != null ? edge.getId() : (edge.getSource() + "->" + edge.getTarget());
            enterNode(ctx, edge.getTarget(), branchKey);
            if (InstanceStatus.parse(ctx.getInstance().getStatus()).isTerminal()) {
                break;
            }
        }
        refreshInstanceActiveNodes(ctx);
    }

    /**
     * 当前人工节点或定时节点完成后，沿出边继续推进流程。
     */
    public void advanceFromCompletedNode(ExecutionContext ctx, String completedNodeKey, String directReturnNodeKey) {
        WfInstance instance = ctx.getInstance();
        WfNodeExecution latest = nodeExecutionMapper.selectLatestByInstanceAndNode(
                instance.getTenantId(), instance.getInstanceId(), completedNodeKey);
        if (latest != null && "RUNNING".equals(latest.getStatus())) {
            markNodeExecutionCompleted(latest, "COMPLETED");
        }
        // 支持“退回重审直返当前节点”（未改变路由关键字段时）
        if (directReturnNodeKey != null && !directReturnNodeKey.isBlank()
                && ctx.getGraph().node(directReturnNodeKey) != null) {
            enterNode(ctx, directReturnNodeKey, "direct_return:" + completedNodeKey);
            return;
        }
        List<EdgeDef> outgoing = ctx.getGraph().outgoingEdges(completedNodeKey);
        if (outgoing.isEmpty()) {
            completeInstance(ctx, InstanceStatus.PASSED, ctx.getComment(), null);
            return;
        }
        for (EdgeDef edge : outgoing) {
            String branchKey = edge.getId() != null ? edge.getId() : (edge.getSource() + "->" + edge.getTarget());
            enterNode(ctx, edge.getTarget(), branchKey);
            if (InstanceStatus.parse(instance.getStatus()).isTerminal()) {
                break;
            }
        }
        refreshInstanceActiveNodes(ctx);
    }

    /**
     * 终结流程实例并原子写入 Outbox 回调、关闭剩余待办与同步企微卡片。
     */
    public void completeInstance(ExecutionContext ctx, InstanceStatus terminalStatus,
                                 String comment, String terminalReason) {
        WfInstance instance = ctx.getInstance();
        InstanceStatus current = InstanceStatus.parse(instance.getStatus());
        if (current != null && current.isTerminal()) {
            return;
        }
        stateMachine.assertTransition(instance.getStatus(), terminalStatus);

        LocalDateTime now = LocalDateTime.now();
        List<WfTask> openTasks = taskMapper.selectByInstanceAndStatus(instance.getTenantId(), instance.getInstanceId(), "TODO");
        Set<Long> notifyUsers = new LinkedHashSet<>(ctx.getWsNotifyUsers());
        notifyUsers.add(instance.getStartUserId());
        for (WfTask t : openTasks) {
            if (t.getAssigneeId() != null) {
                notifyUsers.add(t.getAssigneeId());
            }
            if (t.getProxyUserId() != null) {
                notifyUsers.add(t.getProxyUserId());
            }
        }

        taskMapper.cancelAllTodoByInstance(instance.getTenantId(), instance.getInstanceId(), now);
        nodeExecutionMapper.cancelRunningByInstance(instance.getTenantId(), instance.getInstanceId(), now);
        candidateMapper.cancelPendingByInstance(instance.getTenantId(), instance.getInstanceId());
        countersignGroupMapper.cancelVotingByInstance(instance.getTenantId(), instance.getInstanceId());
        gatewayActivationMapper.cancelByInstance(instance.getTenantId(), instance.getInstanceId());

        instance.setStatus(terminalStatus.name());
        instance.setCurrentNodeKeys("");
        instance.setCurrentNodeNames("");
        instance.setEndTime(now);
        if (instance.getStartTime() != null) {
            instance.setDurationMs(Math.max(0L, Duration.between(instance.getStartTime(), now).toMillis()));
        }
        persistInstanceJsonFields(ctx);
        instanceMapper.updateById(instance);

        // 1. 同一事务写业务终态 Outbox 回调
        outboxLifecyclePublisher.publishTerminalInTx(
                instance, terminalStatus, ctx.getOperatorId(), ctx.getOperatorName(), comment, terminalReason);

        // 2. 同一事务写 IM 卡片关闭同步事件
        notificationService.publishImCardSyncInTx(
                instance.getTenantId(), "INSTANCE_" + terminalStatus.name(),
                instance.getInstanceId(), null, notifyUsers);

        // 3. 推 WebSocket 实时刷新前端
        notificationService.pushTaskChangedWs(
                notifyUsers, instance.getInstanceId(), null, terminalStatus.name(),
                instance.getBusinessType(), instance.getBusinessId());

        // 4. 若当前是同步子流程，回写 outputMapping 并唤醒/联动父流程（子流程驳回或终止不再令父流程永久挂死）
        if (instance.getParentInstanceId() != null && !instance.getParentInstanceId().isBlank()) {
            WfInstance parent = instanceMapper.selectByTenantAndId(instance.getTenantId(), instance.getParentInstanceId());
            if (parent != null && InstanceStatus.RUNNING.name().equals(parent.getStatus())) {
                ExecutionContext parentCtx = buildContext(parent, ctx.getOperatorId(), ctx.getOperatorName(),
                        terminalStatus.isApprovedOutcome() ? "子流程完成自动推进" : "子流程未通过联动终止");
                NodeDef parentNode = parentCtx.getGraph() != null ? parentCtx.getGraph().node(instance.getParentNodeKey()) : null;
                com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig parentCfg = parentNode != null && parentNode.getConfig() != null
                        ? parentNode.getConfig() : new com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig();
                if (terminalStatus.isApprovedOutcome()) {
                    if (parentCfg.getOutputMapping() != null && !parentCfg.getOutputMapping().isEmpty()) {
                        Map<String, Object> childVars = ctx.mergedVariables();
                        for (Map.Entry<String, String> mapping : parentCfg.getOutputMapping().entrySet()) {
                            if (mapping.getKey() != null && mapping.getValue() != null) {
                                parentCtx.getFormData().put(mapping.getKey(), childVars.get(mapping.getValue()));
                            }
                        }
                        persistInstanceJsonFields(parentCtx);
                    }
                    advanceFromCompletedNode(parentCtx, instance.getParentNodeKey(), null);
                } else if ("SYNC".equalsIgnoreCase(parentCfg.getSubProcessMode())) {
                    String reason = "子流程「" + instance.getProcessName() + "」未通过(" + terminalStatus.name() + ")"
                            + (comment != null && !comment.isBlank() ? "：" + comment : "");
                    completeInstance(parentCtx, InstanceStatus.REJECTED, reason, reason);
                }
            }
        }
    }

    public void refreshInstanceActiveNodes(ExecutionContext ctx) {
        WfInstance instance = ctx.getInstance();
        InstanceStatus current = InstanceStatus.parse(instance.getStatus());
        if (current != null && current.isTerminal()) {
            return;
        }
        List<WfTask> todos = taskMapper.selectByInstanceAndStatus(instance.getTenantId(), instance.getInstanceId(), "TODO");
        Set<String> keys = new LinkedHashSet<>();
        Set<String> names = new LinkedHashSet<>();
        for (WfTask t : todos) {
            keys.add(t.getNodeKey());
            names.add(t.getNodeName());
        }
        if (keys.isEmpty()) {
            List<WfNodeExecution> execs = nodeExecutionMapper.selectByInstanceId(instance.getTenantId(), instance.getInstanceId());
            for (WfNodeExecution e : execs) {
                if ("RUNNING".equals(e.getStatus())) {
                    keys.add(e.getNodeKey());
                    names.add(e.getNodeName());
                }
            }
        }
        instance.setCurrentNodeKeys(String.join(",", keys));
        instance.setCurrentNodeNames(String.join(",", names));
        persistInstanceJsonFields(ctx);
        instanceMapper.updateById(instance);
    }

    private void markNodeExecutionCompleted(WfNodeExecution exec, String status) {
        LocalDateTime now = LocalDateTime.now();
        exec.setStatus(status);
        exec.setEndTime(now);
        if (exec.getStartTime() != null) {
            exec.setDurationMs(Math.max(0L, Duration.between(exec.getStartTime(), now).toMillis()));
        }
        nodeExecutionMapper.updateById(exec);
    }

    private void persistInstanceJsonFields(ExecutionContext ctx) {
        WfInstance instance = ctx.getInstance();
        try {
            if (ctx.getFormData() != null) {
                instance.setFormDataJson(objectMapper.writeValueAsString(ctx.getFormData()));
            }
            if (ctx.getEngineState() != null) {
                instance.setEngineStateJson(objectMapper.writeValueAsString(ctx.getEngineState()));
            }
        } catch (Exception ex) {
            log.warn("[ExecutionEngine] 序列化实例上下文失败 instanceId={} err={}", instance.getInstanceId(), ex.getMessage());
        }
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
