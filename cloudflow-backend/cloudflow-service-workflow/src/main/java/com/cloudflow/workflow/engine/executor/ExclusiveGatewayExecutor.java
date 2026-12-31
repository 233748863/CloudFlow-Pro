package com.cloudflow.workflow.engine.executor;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.engine.core.ExecutionContext;
import com.cloudflow.workflow.engine.expression.SafeExpressionEvaluator;
import com.cloudflow.workflow.exception.WorkflowException;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 排他条件网关执行器（严格按优先级命中首条满足条件的分支，未命中走默认分支）。
 */
@Component
@RequiredArgsConstructor
public class ExclusiveGatewayExecutor implements NodeExecutor {

    private final SafeExpressionEvaluator expressionEvaluator;

    @Override
    public NodeType supportedType() {
        return NodeType.EXCLUSIVE_GATEWAY;
    }

    @Override
    public ExecutionOutcome execute(ExecutionContext ctx, NodeDef node, WfNodeExecution execution, String incomingBranchKey) {
        List<EdgeDef> outgoing = ctx.getGraph().outgoingEdges(node.getId());
        if (outgoing.isEmpty()) {
            return ExecutionOutcome.proceed(List.of());
        }
        if (outgoing.size() == 1) {
            return ExecutionOutcome.proceed(outgoing);
        }
        Map<String, Object> vars = ctx.mergedVariables();
        EdgeDef defaultEdge = null;
        for (EdgeDef edge : outgoing) {
            if (Boolean.TRUE.equals(edge.getIsDefault())) {
                defaultEdge = edge;
                continue;
            }
            if (edgeMatches(edge, vars)) {
                return ExecutionOutcome.proceed(List.of(edge));
            }
        }
        if (defaultEdge != null) {
            return ExecutionOutcome.proceed(List.of(defaultEdge));
        }
        throw WorkflowException.invalidState("排他条件网关「" + node.getTitle() + "」没有任何分支命中且未设置默认分支");
    }

    private boolean edgeMatches(EdgeDef edge, Map<String, Object> vars) {
        if (edge.getConditionGroup() != null && edge.getConditionGroup().getRules() != null
                && !edge.getConditionGroup().getRules().isEmpty()) {
            return expressionEvaluator.evaluateConditionGroup(edge.getConditionGroup(), vars);
        }
        if (edge.getConditionExpr() != null && !edge.getConditionExpr().isBlank()) {
            return expressionEvaluator.evaluateBooleanExpr(edge.getConditionExpr(), vars);
        }
        return true;
    }
}
