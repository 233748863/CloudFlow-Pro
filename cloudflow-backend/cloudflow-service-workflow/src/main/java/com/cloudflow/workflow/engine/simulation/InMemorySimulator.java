package com.cloudflow.workflow.engine.simulation;

import com.cloudflow.workflow.domain.dsl.GovernanceContract;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.EdgeDef;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeConfig;
import com.cloudflow.workflow.domain.dsl.WorkflowGraphDsl.NodeDef;
import com.cloudflow.workflow.domain.enums.DedupMode;
import com.cloudflow.workflow.domain.enums.NodeType;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.SimulationResultVO;
import com.cloudflow.workflow.domain.vo.designer.DesignerVos.SimulationStepVO;
import com.cloudflow.workflow.domain.vo.directory.AuthDirectoryResolveVO.DirectoryUserVO;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.PreviewAssigneeVO;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.PreviewNodeVO;
import com.cloudflow.workflow.domain.vo.launch.LaunchVos.RoutePreviewVO;
import com.cloudflow.workflow.engine.core.GraphCompiler;
import com.cloudflow.workflow.engine.core.GraphCompiler.CompiledGraph;
import com.cloudflow.workflow.engine.expression.SafeExpressionEvaluator;
import com.cloudflow.workflow.engine.participant.DedupPolicy;
import com.cloudflow.workflow.engine.participant.ParticipantResolver;
import com.cloudflow.workflow.engine.sandbox.GroovyWhitelistSandbox;
import com.cloudflow.workflow.exception.WorkflowException;
import com.cloudflow.workflow.service.integration.WorkflowDirectoryService;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 纯内存零落库仿真与发起前审批路径预演引擎。
 */
@Component
@RequiredArgsConstructor
public class InMemorySimulator {

    private static final int MAX_STEPS = 120;

    private final GraphCompiler graphCompiler;
    private final SafeExpressionEvaluator expressionEvaluator;
    private final ParticipantResolver participantResolver;
    private final DedupPolicy dedupPolicy;
    private final GroovyWhitelistSandbox groovySandbox;
    private final WorkflowDirectoryService directoryService;

    public SimulationResultVO simulate(Long tenantId, WorkflowGraphDsl dsl, Long startUserId,
                                       Map<String, Object> formData, Map<String, List<Long>> nodeAssignees) {
        SimulationResultVO result = new SimulationResultVO();
        CompiledGraph graph = graphCompiler.compile(dsl);
        if (graph.getStartNode() == null) {
            result.setPassed(false);
            result.setEndStatus("INVALID");
            result.getWarnings().add("流程缺少开始节点");
            return result;
        }
        Long startDeptId = null;
        if (startUserId != null) {
            DirectoryUserVO starter = directoryService.getUser(tenantId, startUserId);
            startDeptId = starter != null ? starter.getDeptId() : null;
        }
        Map<String, Object> vars = new LinkedHashMap<>();
        if (formData != null) {
            vars.putAll(formData);
            vars.put("form", formData);
        }
        DedupMode dedupMode = dsl.getSettings() != null
                ? DedupMode.parseOrDefault(dsl.getSettings().getDedupMode(), DedupMode.NONE)
                : DedupMode.NONE;

        Deque<String> queue = new ArrayDeque<>();
        Set<String> visitedNodes = new LinkedHashSet<>();
        Set<String> visitedEdges = new LinkedHashSet<>();
        Set<Long> seenApprovers = new LinkedHashSet<>();
        Long prevApprover = null;
        queue.add(graph.getStartNode().getId());

        int stepOrder = 0;
        boolean reachedEnd = false;
        while (!queue.isEmpty() && stepOrder < MAX_STEPS) {
            String nodeId = queue.poll();
            NodeDef node = graph.node(nodeId);
            if (node == null) {
                continue;
            }
            visitedNodes.add(nodeId);
            NodeType type = NodeType.parse(node.getType());
            stepOrder++;

            SimulationStepVO step = new SimulationStepVO();
            step.setStepOrder(stepOrder);
            step.setNodeId(nodeId);
            step.setNodeName(node.getTitle());
            step.setNodeType(type != null ? type.name() : node.getType());
            step.setOutcome("PASS");

            if (type == NodeType.APPROVAL || type == NodeType.HANDLING) {
                List<Long> assignees = participantResolver.resolve(
                        tenantId, node, startUserId, startDeptId, vars, nodeAssignees, new GovernanceContract());
                Map<Long, DirectoryUserVO> users = directoryService.getUsersByIds(tenantId, assignees);
                for (Long uid : assignees) {
                    DirectoryUserVO u = users.get(uid);
                    step.getAssigneeNames().add(u != null ? u.displayName() : ("用户" + uid));
                }
                if (assignees.isEmpty()) {
                    NodeConfig ncfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
                    String src = ncfg.getApproverSource();
                    String emptyPol = ncfg.getEmptyAssigneePolicy();
                    if ("INITIATOR_SELECTED".equalsIgnoreCase(src)) {
                        step.setOutcome("NEED_SELECT");
                        step.setDetail("发起人自选审批人（待选择）");
                    } else if ("TRANSFER_ADMIN".equalsIgnoreCase(emptyPol) || "ESCALATE_ADMIN".equalsIgnoreCase(emptyPol)
                            || "FALLBACK_ADMIN".equalsIgnoreCase(emptyPol) || "ASSIGN_ADMIN".equalsIgnoreCase(emptyPol)) {
                        List<DirectoryUserVO> admins = directoryService.listUsersByRoleCodes(tenantId, List.of("admin"));
                        DirectoryUserVO picked = admins.stream()
                                .filter(u -> u.getUserId() != null && !u.getUserId().equals(startUserId))
                                .findFirst()
                                .orElse(admins.isEmpty() ? null : admins.get(0));
                        if (picked != null) {
                            step.getAssigneeNames().add(picked.displayName());
                            step.setOutcome("PASS");
                            step.setDetail("审批人为空，按策略转交管理员: " + picked.displayName());
                        } else {
                            step.setOutcome("WARN_EMPTY");
                            step.setDetail("未匹配到在职审批人或管理员");
                            result.getWarnings().add("节点「" + node.getTitle() + "」未匹配到有效在职人员");
                        }
                    } else if ("AUTO_PASS".equalsIgnoreCase(emptyPol) || "SKIP".equalsIgnoreCase(emptyPol)) {
                        step.setOutcome("SKIPPED_EMPTY");
                        step.setDetail("审批人为空按策略自动通过");
                    } else {
                        step.setOutcome("WARN_EMPTY");
                        step.setDetail("未匹配到在职审批人");
                        result.getWarnings().add("节点「" + node.getTitle() + "」未匹配到有效在职人员");
                    }
                } else if (dedupPolicy.shouldAutoSkip(dedupMode, node, assignees, prevApprover, seenApprovers, Set.of())) {
                    step.setOutcome("SKIPPED_DEDUP");
                    step.setDetail("命中同人去重策略(" + dedupMode.getLabel() + ")自动跳过");
                } else {
                    if (assignees.size() == 1) {
                        prevApprover = assignees.get(0);
                    }
                    seenApprovers.addAll(assignees);
                    step.setDetail(type == NodeType.HANDLING ? "经办办理" : "审批人: " + String.join("、", step.getAssigneeNames()));
                }
            } else if (type == NodeType.END) {
                reachedEnd = true;
                step.setDetail("流程正常结束");
                result.getSteps().add(step);
                continue;
            } else if (type == NodeType.SCRIPT) {
                NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
                if (cfg.getScriptBody() != null && !cfg.getScriptBody().isBlank()) {
                    try {
                        Object output = groovySandbox.execute(cfg.getScriptBody(), vars);
                        if (cfg.getOutputVariable() != null && !cfg.getOutputVariable().isBlank()) {
                            vars.put(cfg.getOutputVariable().trim(), output);
                        }
                        step.setDetail("沙箱脚本执行成功，结果=" + String.valueOf(output));
                    } catch (WorkflowException ex) {
                        step.setOutcome("BLOCKED");
                        step.setDetail(ex.getMessage());
                        result.getWarnings().add("脚本节点「" + node.getTitle() + "」被沙箱拦截: " + ex.getMessage());
                        result.getSteps().add(step);
                        break;
                    }
                } else {
                    step.setDetail("空脚本直通");
                }
            } else if (type == NodeType.NOTIFICATION) {
                step.setDetail("触发通知与群机器人播报");
            } else if (type == NodeType.CC) {
                step.setDetail("发送抄送知会");
            }

            result.getSteps().add(step);

            List<EdgeDef> nextEdges = selectOutgoingEdges(type, node, graph.outgoingEdges(nodeId), vars, result.getWarnings());
            for (EdgeDef edge : nextEdges) {
                if (edge.getId() != null) {
                    visitedEdges.add(edge.getId());
                }
                if (visitedNodes.size() < MAX_STEPS) {
                    queue.add(edge.getTarget());
                }
            }
        }

        result.setVisitedNodeIds(new ArrayList<>(visitedNodes));
        result.setVisitedEdgeIds(new ArrayList<>(visitedEdges));
        result.setPassed(reachedEnd && result.getWarnings().isEmpty());
        result.setEndStatus(reachedEnd ? "PASSED" : "INCOMPLETE");
        return result;
    }

    public RoutePreviewVO previewRoute(Long tenantId, WorkflowGraphDsl dsl, Long startUserId,
                                       Map<String, Object> formData, Map<String, List<Long>> nodeAssignees) {
        SimulationResultVO sim = simulate(tenantId, dsl, startUserId, formData, nodeAssignees);
        CompiledGraph graph = graphCompiler.compile(dsl);
        Long startDeptId = null;
        if (startUserId != null) {
            DirectoryUserVO starter = directoryService.getUser(tenantId, startUserId);
            startDeptId = starter != null ? starter.getDeptId() : null;
        }
        Map<String, Object> vars = new LinkedHashMap<>();
        if (formData != null) {
            vars.putAll(formData);
            vars.put("form", formData);
        }

        RoutePreviewVO preview = new RoutePreviewVO();
        preview.setWarnings(sim.getWarnings());
        preview.setValid(!"INVALID".equals(sim.getEndStatus()));
        for (SimulationStepVO step : sim.getSteps()) {
            NodeDef node = graph.node(step.getNodeId());
            if (node == null) {
                continue;
            }
            NodeType type = NodeType.parse(node.getType());
            if (type != NodeType.START && type != NodeType.APPROVAL && type != NodeType.HANDLING
                    && type != NodeType.CC && type != NodeType.NOTIFICATION && type != NodeType.END) {
                continue;
            }
            PreviewNodeVO item = new PreviewNodeVO();
            item.setNodeKey(node.getId());
            item.setNodeName(node.getTitle());
            item.setNodeType(type.name());
            NodeConfig cfg = node.getConfig() != null ? node.getConfig() : new NodeConfig();
            item.setSignMode(cfg.getSignMode());
            item.setApproverSource(cfg.getApproverSource());
            item.setInitiatorSelectRequired("INITIATOR_SELECTED".equalsIgnoreCase(cfg.getApproverSource()));
            item.setSkippedByDedup("SKIPPED_DEDUP".equals(step.getOutcome()));
            item.setSkipReason("SKIPPED_DEDUP".equals(step.getOutcome()) ? step.getDetail() : null);

            if (type == NodeType.APPROVAL || type == NodeType.HANDLING || type == NodeType.CC) {
                List<Long> uids = participantResolver.resolve(
                        tenantId, node, startUserId, startDeptId, vars, nodeAssignees, new GovernanceContract());
                Map<Long, DirectoryUserVO> users = directoryService.getUsersByIds(tenantId, uids);
                for (Long uid : uids) {
                    DirectoryUserVO u = users.get(uid);
                    PreviewAssigneeVO a = new PreviewAssigneeVO();
                    a.setUserId(uid);
                    a.setUserName(u != null ? u.displayName() : ("用户" + uid));
                    a.setDeptName(u != null ? u.getDeptName() : null);
                    a.setAvatar(u != null ? u.getAvatar() : null);
                    item.getAssignees().add(a);
                }
            }
            preview.getSteps().add(item);
        }
        return preview;
    }

    private List<EdgeDef> selectOutgoingEdges(NodeType type, NodeDef node, List<EdgeDef> outgoing,
                                              Map<String, Object> vars, List<String> warnings) {
        if (outgoing == null || outgoing.isEmpty()) {
            return List.of();
        }
        if (type == NodeType.EXCLUSIVE_GATEWAY && outgoing.size() > 1) {
            EdgeDef defaultEdge = null;
            for (EdgeDef edge : outgoing) {
                if (Boolean.TRUE.equals(edge.getIsDefault())) {
                    defaultEdge = edge;
                    continue;
                }
                if (matches(edge, vars)) {
                    return List.of(edge);
                }
            }
            if (defaultEdge != null) {
                return List.of(defaultEdge);
            }
            warnings.add("排他网关「" + node.getTitle() + "」无任何条件分支命中");
            return List.of();
        }
        if (type == NodeType.INCLUSIVE_GATEWAY && outgoing.size() > 1) {
            List<EdgeDef> matched = new ArrayList<>();
            EdgeDef defaultEdge = null;
            for (EdgeDef edge : outgoing) {
                if (Boolean.TRUE.equals(edge.getIsDefault())) {
                    defaultEdge = edge;
                    continue;
                }
                if (matches(edge, vars)) {
                    matched.add(edge);
                }
            }
            if (matched.isEmpty() && defaultEdge != null) {
                matched.add(defaultEdge);
            }
            return matched;
        }
        return outgoing;
    }

    private boolean matches(EdgeDef edge, Map<String, Object> vars) {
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
