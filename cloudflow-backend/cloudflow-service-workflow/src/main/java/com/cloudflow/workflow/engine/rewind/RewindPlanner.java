package com.cloudflow.workflow.engine.rewind;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.ConditionRule;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.entity.WfNodeExecution;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.domain.enums.RejectStrategy;
import com.cloudflow.workflow.domain.vo.approval.ApprovalVos.RewindTargetVO;
import com.cloudflow.workflow.engine.core.GraphCompiler.CompiledGraph;
import com.cloudflow.workflow.exception.WorkflowException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 审批退回与重提路由重算规划器（支持 5 种退回策略 + 关键路由字段变更自动重算分支）。
 */
@Component
public class RewindPlanner {

    /**
     * 计算当前节点可退回的历史已走过节点清单（供前端驳回弹窗下拉选择）。
     */
    public List<RewindTargetVO> listRewindTargets(List<WfNodeExecution> executions, String currentNodeKey) {
        Map<String, RewindTargetVO> seen = new LinkedHashMap<>();
        for (WfNodeExecution exec : executions) {
            if (!"COMPLETED".equals(exec.getStatus())) {
                continue;
            }
            if (Objects.equals(exec.getNodeKey(), currentNodeKey)) {
                continue;
            }
            NodeType type = NodeType.parse(exec.getNodeType());
            if (type == NodeType.START || type == NodeType.APPROVAL || type == NodeType.HANDLING) {
                RewindTargetVO target = new RewindTargetVO();
                target.setNodeKey(exec.getNodeKey());
                target.setNodeName(exec.getNodeName());
                seen.put(exec.getNodeKey(), target);
            }
        }
        return new ArrayList<>(seen.values());
    }

    /**
     * 解析退回目标节点 Key。
     */
    public String resolveTargetNodeKey(RejectStrategy strategy, String currentNodeKey,
                                       String requestedTargetNodeKey, CompiledGraph graph,
                                       List<WfNodeExecution> executions) {
        return switch (strategy) {
            case TERMINATE -> null;
            case TO_INITIATOR, RETURN_TO_CURRENT -> {
                NodeDef start = graph.getStartNode();
                if (start == null) {
                    throw WorkflowException.invalidState("流程缺少开始节点，无法退回发起人");
                }
                yield start.getId();
            }
            case TO_PREVIOUS_NODE -> {
                List<RewindTargetVO> targets = listRewindTargets(executions, currentNodeKey);
                if (targets.isEmpty()) {
                    yield graph.getStartNode() != null ? graph.getStartNode().getId() : null;
                }
                yield targets.get(targets.size() - 1).getNodeKey();
            }
            case TO_SPECIFIED_NODE -> {
                if (requestedTargetNodeKey == null || requestedTargetNodeKey.isBlank()) {
                    throw WorkflowException.validationError("退回指定节点必须明确指定目标节点");
                }
                List<RewindTargetVO> targets = listRewindTargets(executions, currentNodeKey);
                boolean allowed = targets.stream().anyMatch(t -> requestedTargetNodeKey.equals(t.getNodeKey()));
                if (!allowed) {
                    throw WorkflowException.validationError("目标节点尚未执行过，不允许退回至: " + requestedTargetNodeKey);
                }
                yield requestedTargetNodeKey;
            }
        };
    }

    /**
     * 提取流程中所有条件网关分支引用的关键路由字段名集合。
     */
    public Set<String> extractRoutingFields(CompiledGraph graph) {
        Set<String> fields = new LinkedHashSet<>();
        if (graph == null || graph.getDsl() == null || graph.getDsl().getEdges() == null) {
            return fields;
        }
        for (EdgeDef edge : graph.getDsl().getEdges()) {
            if (edge.getConditionGroup() != null && edge.getConditionGroup().getRules() != null) {
                for (ConditionRule rule : edge.getConditionGroup().getRules()) {
                    if (rule.getField() != null && !rule.getField().isBlank()) {
                        fields.add(normalizeFieldKey(rule.getField()));
                    }
                }
            }
        }
        return fields;
    }

    /**
     * 判断退回修改重提时，关键路由字段是否发生了实质变更。
     */
    public boolean hasRoutingFieldChanged(CompiledGraph graph, Map<String, Object> beforeFormData,
                                          Map<String, Object> afterFormData) {
        Set<String> routingFields = extractRoutingFields(graph);
        if (routingFields.isEmpty()) {
            return false;
        }
        for (String field : routingFields) {
            Object oldVal = beforeFormData != null ? beforeFormData.get(field) : null;
            Object newVal = afterFormData != null ? afterFormData.get(field) : null;
            if (!Objects.equals(oldVal == null ? null : String.valueOf(oldVal),
                    newVal == null ? null : String.valueOf(newVal))) {
                return true;
            }
        }
        return false;
    }

    private String normalizeFieldKey(String raw) {
        String trimmed = raw.trim();
        return trimmed.startsWith("form.") ? trimmed.substring(5) : trimmed;
    }
}
