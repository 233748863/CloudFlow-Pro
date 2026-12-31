package com.cloudflow.workflow.engine.core;

import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.ValidationIssueVO;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.ValidationResultVO;
import com.cloudflow.workflow.engine.core.GraphCompiler.CompiledGraph;
import com.cloudflow.workflow.engine.sandbox.GroovyWhitelistSandbox;
import com.cloudflow.workflow.exception.WorkflowException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 流程拓扑静态校验器与死锁环路扫描器（兼判定极简竖向流模式兼容边界）。
 */
@Component
@RequiredArgsConstructor
public class TopologyValidator {

    private final GraphCompiler graphCompiler;
    private final GroovyWhitelistSandbox groovySandbox;

    public ValidationResultVO validate(WorkflowGraphDsl dsl) {
        ValidationResultVO result = new ValidationResultVO();
        result.setValid(true);
        result.setSimpleModeCompatible(true);

        if (dsl == null || dsl.getNodes() == null || dsl.getNodes().isEmpty()) {
            addError(result, "EMPTY_GRAPH", null, null, "流程画布为空，至少需要一个开始节点和一个结束节点");
            return result;
        }

        CompiledGraph graph = graphCompiler.compile(dsl);
        int startCount = 0;
        int endCount = 0;
        for (NodeDef node : dsl.getNodes()) {
            NodeType type = NodeType.parse(node.getType());
            if (type == null) {
                addError(result, "UNKNOWN_NODE_TYPE", node.getId(), null, "存在不支持的节点类型: " + node.getType());
                continue;
            }
            if (type == NodeType.START) {
                startCount++;
            } else if (type == NodeType.END) {
                endCount++;
            }
            validateNodeConfig(node, type, graph, result);
        }

        if (startCount != 1) {
            addError(result, "START_NODE_COUNT", null, null, "流程必须且仅能包含 1 个开始节点，当前数量: " + startCount);
        }
        if (endCount < 1) {
            addError(result, "END_NODE_MISSING", null, null, "流程至少需要 1 个结束节点");
        }

        if (graph.getStartNode() != null) {
            checkReachabilityAndOrphans(graph, result);
            checkCycles(graph, result);
            checkSimpleModeCompatibility(graph, result);
        }
        result.setValid(result.getErrors().isEmpty());
        return result;
    }

    private void validateNodeConfig(NodeDef node, NodeType type, CompiledGraph graph, ValidationResultVO result) {
        NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
        List<EdgeDef> out = graph.outgoingEdges(node.getId());
        List<EdgeDef> in = graph.incomingEdges(node.getId());

        if (type == NodeType.START && !in.isEmpty()) {
            addError(result, "START_HAS_INCOMING", node.getId(), null, "开始节点不允许存在入边");
        }
        if (type == NodeType.END && !out.isEmpty()) {
            addError(result, "END_HAS_OUTGOING", node.getId(), null, "结束节点不允许存在出边");
        }
        if (type != NodeType.END && out.isEmpty()) {
            addError(result, "DEAD_END_NODE", node.getId(), null, "节点「" + node.getTitle() + "」缺少后续连线，无法到达结束节点");
        }
        if (type == NodeType.APPROVAL) {
            String src = cfg.getApproverSource();
            if (src == null || src.isBlank()) {
                addWarning(result, "APPROVER_DEFAULT_FALLBACK", node.getId(), null,
                        "审批节点「" + node.getTitle() + "」未显式选择审批人来源，默认按部门主管解析");
            } else if ("USER".equals(src) || "USERS".equals(src)) {
                if (cfg.getApproverIds() == null || cfg.getApproverIds().isEmpty()) {
                    addError(result, "EMPTY_APPROVER_IDS", node.getId(), null,
                            "审批节点「" + node.getTitle() + "」选择指定成员，但未勾选任何审批人");
                }
            } else if ("ROLE".equals(src) && (cfg.getRoleCodes() == null || cfg.getRoleCodes().isEmpty())) {
                addError(result, "EMPTY_ROLE_CODES", node.getId(), null,
                        "审批节点「" + node.getTitle() + "」选择指定角色，但未选择角色编码");
            } else if ("FORM_DEPT_MANAGER".equals(src) && (cfg.getFormDeptField() == null || cfg.getFormDeptField().isBlank())) {
                addError(result, "EMPTY_FORM_DEPT_FIELD", node.getId(), null,
                        "审批节点「" + node.getTitle() + "」必须指定表单部门字段");
            }
        } else if (type == NodeType.HANDLING) {
            String src = cfg.getHandlerSource() != null ? cfg.getHandlerSource() : cfg.getApproverSource();
            if (src == null || src.isBlank()) {
                addWarning(result, "HANDLER_UNSPECIFIED", node.getId(), null,
                        "经办节点「" + node.getTitle() + "」未指定办理人来源");
            }
        } else if (type == NodeType.EXCLUSIVE_GATEWAY && out.size() > 1) {
            boolean hasDefault = out.stream().anyMatch(e -> Boolean.TRUE.equals(e.getIsDefault()));
            if (!hasDefault) {
                addWarning(result, "GATEWAY_NO_DEFAULT", node.getId(), null,
                        "排他网关「" + node.getTitle() + "」建议设置一条默认兜底分支，防止条件全不命中时卡单");
            }
        } else if (type == NodeType.HTTP_TRIGGER && (cfg.getHttpUrl() == null || cfg.getHttpUrl().isBlank())) {
            addError(result, "HTTP_URL_EMPTY", node.getId(), null, "HTTP 触发器「" + node.getTitle() + "」缺少目标 URL");
        } else if (type == NodeType.SCRIPT) {
            try {
                groovySandbox.validateScriptSyntaxSafety(cfg.getScriptBody());
            } catch (WorkflowException ex) {
                addError(result, "SCRIPT_SECURITY_REJECTED", node.getId(), null,
                        "脚本节点「" + node.getTitle() + "」安全校验未通过: " + ex.getMessage());
            }
        } else if (type == NodeType.SUB_PROCESS && (cfg.getSubProcessKey() == null || cfg.getSubProcessKey().isBlank())) {
            addError(result, "SUB_PROCESS_EMPTY", node.getId(), null, "子流程节点「" + node.getTitle() + "」未选择目标子流程");
        }
    }

    private void checkReachabilityAndOrphans(CompiledGraph graph, ValidationResultVO result) {
        Set<String> reachableFromStart = new HashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        queue.add(graph.getStartNode().getId());
        reachableFromStart.add(graph.getStartNode().getId());
        while (!queue.isEmpty()) {
            String curr = queue.poll();
            for (EdgeDef edge : graph.outgoingEdges(curr)) {
                if (reachableFromStart.add(edge.getTarget())) {
                    queue.add(edge.getTarget());
                }
            }
        }
        for (NodeDef node : graph.getNodeMap().values()) {
            if (!reachableFromStart.contains(node.getId())) {
                addError(result, "ORPHAN_NODE", node.getId(), null,
                        "孤立节点「" + node.getTitle() + "」无法从开始节点到达");
            }
        }

        // 反向检查能否到达任意 END 节点
        Set<String> canReachEnd = new HashSet<>();
        Deque<String> revQueue = new ArrayDeque<>();
        for (NodeDef end : graph.getEndNodes()) {
            canReachEnd.add(end.getId());
            revQueue.add(end.getId());
        }
        while (!revQueue.isEmpty()) {
            String curr = revQueue.poll();
            for (EdgeDef edge : graph.incomingEdges(curr)) {
                if (canReachEnd.add(edge.getSource())) {
                    revQueue.add(edge.getSource());
                }
            }
        }
        for (String nodeId : reachableFromStart) {
            if (!canReachEnd.contains(nodeId)) {
                NodeDef node = graph.node(nodeId);
                addError(result, "NO_PATH_TO_END", nodeId, null,
                        "节点「" + (node != null ? node.getTitle() : nodeId) + "」存在死路，无法流转至结束节点");
            }
        }
    }

    private void checkCycles(CompiledGraph graph, ValidationResultVO result) {
        Map<String, Integer> color = new HashMap<>();
        List<String> cycleNodes = new ArrayList<>();
        for (String nodeId : graph.getNodeMap().keySet()) {
            if (color.getOrDefault(nodeId, 0) == 0) {
                dfsCycle(nodeId, graph, color, cycleNodes);
            }
        }
        if (!cycleNodes.isEmpty()) {
            result.setSimpleModeCompatible(false);
            for (String nodeId : cycleNodes) {
                NodeDef node = graph.node(nodeId);
                addError(result, "CYCLE_DEADLOCK", nodeId, null,
                        "检测到潜在死锁环路经过节点「" + (node != null ? node.getTitle() : nodeId) + "」，请消除回环连线");
            }
        }
    }

    private void dfsCycle(String nodeId, CompiledGraph graph, Map<String, Integer> color, List<String> cycleNodes) {
        color.put(nodeId, 1);
        for (EdgeDef edge : graph.outgoingEdges(nodeId)) {
            int state = color.getOrDefault(edge.getTarget(), 0);
            if (state == 1) {
                if (!cycleNodes.contains(edge.getTarget())) {
                    cycleNodes.add(edge.getTarget());
                }
            } else if (state == 0) {
                dfsCycle(edge.getTarget(), graph, color, cycleNodes);
            }
        }
        color.put(nodeId, 2);
    }

    private void checkSimpleModeCompatibility(CompiledGraph graph, ValidationResultVO result) {
        for (NodeDef node : graph.getNodeMap().values()) {
            NodeType type = NodeType.parse(node.getType());
            int inCount = graph.incomingEdges(node.getId()).size();
            if (inCount >= 2 && type != NodeType.END && (type == null || !type.isGateway())) {
                result.setSimpleModeCompatible(false);
                addWarning(result, "PRO_MODE_ONLY_MULTI_JOIN", node.getId(), null,
                        "节点「" + node.getTitle() + "」存在 " + inCount + " 条跨分支自由汇聚入边，仅支持在专业画布模式下编辑");
            }
        }
    }

    private void addError(ValidationResultVO res, String code, String nodeId, String edgeId, String msg) {
        ValidationIssueVO issue = new ValidationIssueVO();
        issue.setCode(code);
        issue.setNodeId(nodeId);
        issue.setEdgeId(edgeId);
        issue.setMessage(msg);
        res.getErrors().add(issue);
    }

    private void addWarning(ValidationResultVO res, String code, String nodeId, String edgeId, String msg) {
        ValidationIssueVO issue = new ValidationIssueVO();
        issue.setCode(code);
        issue.setNodeId(nodeId);
        issue.setEdgeId(edgeId);
        issue.setMessage(msg);
        res.getWarnings().add(issue);
    }
}
