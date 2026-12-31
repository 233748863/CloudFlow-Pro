package com.cloudflow.workflow.engine.executor;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfInstance;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.expression.SafeExpressionEvaluator;
import com.cloudflow.workflow.engine.gateway.GatewayCoordinator;
import com.cloudflow.workflow.exception.WorkflowException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 包容网关执行器（同时激活所有满足条件的出口分支，并按激活分支数自动汇聚）。
 */
@Component
@RequiredArgsConstructor
public class InclusiveGatewayExecutor implements NodeExecutor {

    private final SafeExpressionEvaluator expressionEvaluator;
    private final GatewayCoordinator gatewayCoordinator;

    @Override
    public NodeType supportedType() {
        return NodeType.INCLUSIVE_GATEWAY;
    }

    @Override
    public ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey) {
        WfInstance instance = ctx.getInstance();
        NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
        if (ctx.getGraph().incomingEdges(node.getId()).size() >= 2) {
            boolean released = gatewayCoordinator.arriveAndCheckRelease(
                    instance.getTenantId(), instance.getInstanceId(), node.getId(), incomingBranchKey, cfg.getJoinStrategy());
            if (!released) {
                return ExecutionOutcome.waitHere();
            }
        }
        List<EdgeDef> outgoing = ctx.getGraph().outgoingEdges(node.getId());
        if (outgoing.size() <= 1) {
            return ExecutionOutcome.proceed(outgoing);
        }
        Map<String, Object> vars = ctx.mergedVariables();
        List<EdgeDef> matched = new ArrayList<>();
        EdgeDef defaultEdge = null;
        for (EdgeDef edge : outgoing) {
            if (Boolean.TRUE.equals(edge.getIsDefault())) {
                defaultEdge = edge;
                continue;
            }
            boolean hit = (edge.getConditionGroup() != null && edge.getConditionGroup().getRules() != null
                    && !edge.getConditionGroup().getRules().isEmpty())
                    ? expressionEvaluator.evaluateConditionGroup(edge.getConditionGroup(), vars)
                    : expressionEvaluator.evaluateBooleanExpr(edge.getConditionExpr(), vars);
            if (hit) {
                matched.add(edge);
            }
        }
        if (matched.isEmpty() && defaultEdge != null) {
            matched.add(defaultEdge);
        }
        if (matched.isEmpty()) {
            throw WorkflowException.invalidState("包容网关「" + node.getTitle() + "」无任何分支命中");
        }
        if (matched.size() >= 2) {
            gatewayCoordinator.registerFork(
                    instance.getTenantId(), instance.getInstanceId(), node.getId(), "INCLUSIVE", matched, ctx.getGraph());
        }
        return ExecutionOutcome.proceed(matched);
    }
}
