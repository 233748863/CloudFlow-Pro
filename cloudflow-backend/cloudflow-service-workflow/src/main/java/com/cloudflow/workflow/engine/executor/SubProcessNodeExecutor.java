package com.cloudflow.workflow.engine.executor;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfDefinition;
import com.cloudflow.workflow.domain.entity.WfDefinitionVersion;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.InstanceStatus;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.core.ExecutionEngine;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.mapper.WfDefinitionMapper;
import com.cloudflow.workflow.mapper.WfDefinitionVersionMapper;
import com.cloudflow.workflow.mapper.WfInstanceMapper;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * 子流程节点执行器（支持同步等待 SYNC 与异步触发 ASYNC）。
 */
@Component
@RequiredArgsConstructor
public class SubProcessNodeExecutor implements NodeExecutor {

    private final WfDefinitionMapper definitionMapper;
    private final WfDefinitionVersionMapper versionMapper;
    private final WfInstanceMapper instanceMapper;
    private final ObjectProvider<ExecutionEngine> engineProvider;
    private final ObjectMapper objectMapper;

    @Override
    public NodeType supportedType() {
        return NodeType.SUB_PROCESS;
    }

    @Override
    public ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey) {
        NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
        WfInstance parent = ctx.getInstance();
        WfDefinition subDef = definitionMapper.selectByTenantAndKey(parent.getTenantId(), cfg.getSubProcessKey());
        if (subDef == null || subDef.getActiveVersionId() == null) {
            throw WorkflowException.notFound("子流程未发布或不存在: " + cfg.getSubProcessKey());
        }
        WfDefinitionVersion subVer = versionMapper.selectByTenantAndId(parent.getTenantId(), subDef.getActiveVersionId());
        if (subVer == null) {
            throw WorkflowException.notFound("子流程已发布版本不存在: " + subDef.getActiveVersionId());
        }

        Map<String, Object> childFormData = new LinkedHashMap<>();
        Map<String, Object> parentVars = ctx.mergedVariables();
        if (cfg.getInputMapping() != null && !cfg.getInputMapping().isEmpty()) {
            for (Map.Entry<String, String> entry : cfg.getInputMapping().entrySet()) {
                childFormData.put(entry.getKey(), parentVars.get(entry.getValue()));
            }
        } else {
            childFormData.putAll(ctx.getFormData());
        }

        WfInstance child = new WfInstance();
        child.setInstanceId("wfi_" + UUID.randomUUID().toString().replace("-", ""));
        child.setTenantId(parent.getTenantId());
        child.setDefinitionId(subDef.getDefinitionId());
        child.setDefinitionVersionId(subVer.getVersionId());
        child.setProcessKey(subDef.getProcessKey());
        child.setProcessName(subDef.getProcessName());
        child.setFormId(subVer.getFormId());
        child.setFormVersionNo(subVer.getFormVersionNo());
        child.setProcessNo("SUB-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase());
        child.setTitle("[子流程] " + parent.getTitle());
        child.setBusinessKey("SUB:" + parent.getInstanceId() + ":" + node.getId() + ":" + execution.getAttemptNo());
        child.setPriority(parent.getPriority());
        child.setStatus(InstanceStatus.RUNNING.name());
        child.setStartUserId(parent.getStartUserId());
        child.setStartUserName(parent.getStartUserName());
        child.setStartDeptId(parent.getStartDeptId());
        child.setStarterLeft(0);
        child.setParentInstanceId(parent.getInstanceId());
        child.setParentNodeKey(node.getId());
        child.setStartTime(LocalDateTime.now());
        child.setNodeCount(0);
        child.setTaskCount(0);
        child.setDeleted(0);
        try {
            child.setFormDataJson(objectMapper.writeValueAsString(childFormData));
        } catch (Exception ignored) {
            child.setFormDataJson("{}");
        }
        instanceMapper.insert(child);

        ExecutionEngine engine = engineProvider.getObject();
        ExecutionContext childCtx = engine.buildContext(child, parent.getStartUserId(), parent.getStartUserName(), "父流程自动发起子流程");
        if (childCtx.getGraph().getStartNode() != null) {
            engine.enterNode(childCtx, childCtx.getGraph().getStartNode().getId(), "sub_start");
        }

        if ("SYNC".equalsIgnoreCase(cfg.getSubProcessMode())
                && !InstanceStatus.parse(child.getStatus()).isTerminal()) {
            return ExecutionOutcome.waitHere();
        }
        return ExecutionOutcome.proceed(ctx.getGraph().outgoingEdges(node.getId()));
    }
}
